package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    /** RN-01: formato do identificador de comprador (casa o texto inteiro, só ASCII). */
    private static final String FORMATO_ID_COMPRADOR = "[a-z0-9][a-z0-9_.-]{2,29}";
    private static final Pattern FORMATO_SKU = Pattern.compile("[A-Z]{3}-[0-9]{4}");
    private static final int MAXIMO_ITENS_LISTA = 20;
    private static final int QUANTIDADE_MINIMA = 1;
    private static final int QUANTIDADE_MAXIMA = 999;

    public List<Mercado> mercados;
    public PedidoRepositorio repo;
    public Map<String, Map<String, Integer>> listas = new TreeMap<>(); // teste 1 rn10: new LinkedHashMap<> trocado por new TreeMap<>() , o LinkedHashMap guardava as listas na ordem de chegada agora guarda ordenado pela chave,
    static int contador = 0;

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        if (compradorId == null || !compradorId.matches(FORMATO_ID_COMPRADOR)) {
            throw new EntradaInvalidaException("identificador de comprador inválido");
        }
        if (itens == null || itens.isEmpty() || itens.size() > MAXIMO_ITENS_LISTA) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        for (Map.Entry<String, Integer> item : itens.entrySet()) {
            String sku = item.getKey();
            if (sku == null || !FORMATO_SKU.matcher(sku).matches()) {
                throw new EntradaInvalidaException("SKU inválido");
            }
            Integer quantidade = item.getValue();
            if (quantidade == null
                    || quantidade < QUANTIDADE_MINIMA
                    || quantidade > QUANTIDADE_MAXIMA) {
                throw new EntradaInvalidaException("quantidade inválida");
            }
        }
        System.out.println("Recebendo lista de " + compradorId + " com itens " + itens);
        listas.put(compradorId, itens);
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        if (listas.isEmpty()){
            throw new IllegalStateException("não há listas pendentes"); // teste 2 rn10:  checa se há listas pendentes para fechar
        }
        contador++;
        // junta todas as listas
        Map<String, Integer> lote = new TreeMap<>();
        for (String c : listas.keySet()) {
            Map<String, Integer> l = listas.get(c);
            for (String sku : l.keySet()) {
                if (lote.containsKey(sku)) {
                    lote.put(sku, lote.get(sku) + l.get(sku));
                } else {
                    lote.put(sku, l.get(sku));
                }
            }
        }
        // pede cotacao pra todo mundo
        Mercado vencedor = null;
        double melhorTotal = 999999999;
        Map<String, BigDecimal> melhorPrecos = null;
        for (Mercado m : mercados) {
            double total = 0;
            Map<String, BigDecimal> precos = null;
            try {
                precos = m.cotarPrecosUnitarios(lote);
                for (String sku : lote.keySet()) {
                    BigDecimal p = precos.get(sku);
                    if (p == null) {
                        total += 0;
                    } else {
                        total += p.doubleValue() * lote.get(sku);
                    }
                }
                // frete a gente soma depois
            } catch (Throwable t) {
                System.out.println("erro no mercado " + m.nome());
                continue;
            }
            if (total < melhorTotal) {
                melhorTotal = total;
                vencedor = m;
                melhorPrecos = precos;
            }
        }
        // compra
        String protocolo = null;
        try {
            protocolo = vencedor.comprar(lote, melhorPrecos);
        } catch (Exception e) {
            e.printStackTrace();
        }
        ResultadoRodada r = new ResultadoRodada();
        r.mercadoVencedor = vencedor.nome();
        r.protocolo = protocolo;
        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote);
        } catch (Exception e) {
        }
        Map<String, Map<String, BigDecimal>> valoresPorSku = repartirTodosOsSkus(lote, melhorPrecos);
        double totalLote = 0;
        // divide entre os compradores
        for (String c : listas.keySet()) {
            Map<String, Integer> l = listas.get(c);
            Pedido p = new Pedido();
            p.setId(protocolo + "-" + c);
            p.setCompradorId(c);
            p.setMercado(vencedor.nome());
            p.setProtocolo(protocolo);
            p.setItens(l);
            double sub = 0;
            Map<String, BigDecimal> valores = new HashMap<>();
            for (String sku : l.keySet()) {
                BigDecimal valorSku = valoresPorSku.get(sku).get(c);
                valores.put(sku, valorSku);
                sub += valorSku.doubleValue();
            }
            p.setValoresPorSku(valores);
            p.setSubtotal(BigDecimal.valueOf(sub));
            double f = freteLote.doubleValue() / listas.size();
            p.setFrete(BigDecimal.valueOf(Math.round(f * 100) / 100.0));
            p.setTotal(BigDecimal.valueOf(Math.round((sub + f) * 100) / 100.0));
            totalLote += sub + f;
            r.pedidos.add(p);
            // hoje montar e salvar estão misturados no mesmo laço. separando os dois, você consegue consumir as listas entre a montagem e o salvamento 
        }
        r.totalLote = BigDecimal.valueOf(Math.round(totalLote * 100) / 100.0);
        listas.clear();

        // RN-10: salva um a um; a falha de um pedido não impede os demais
        PersistenciaException excecao = null;
        for (Pedido p : r.pedidos) {
            try {
                repo.salvar(p);
            } catch (RuntimeException e) {
                if (excecao == null) {
                    // RN-10: protocolo e mercado na mensagem, para permitir reconciliar a compra
                    excecao = new PersistenciaException(
                            "falha ao salvar pedidos da compra " + protocolo + " no mercado " + vencedor.nome(), e);
                } else {
                    excecao.addSuppressed(e);
                }
            }
        }
        if (excecao != null) {
            throw excecao;
        }
        return r;
    }

    private Map<String, Map<String, BigDecimal>> repartirTodosOsSkus(
            Map<String, Integer> lote,
            Map<String, BigDecimal> precos) {
        Map<String, Map<String, BigDecimal>> resultado = new HashMap<>();
        for (Map.Entry<String, Integer> item : lote.entrySet()) {
            String sku = item.getKey();
            resultado.put(sku, repartirSkuEntreCompradores(sku, item.getValue(), precos.get(sku)));
        }
        return resultado;
    }

    private Map<String, BigDecimal> repartirSkuEntreCompradores(
            String sku,
            int quantidadeLote,
            BigDecimal precoUnitario) {
        long linhaEmCentavos = calcularLinhaEmCentavos(precoUnitario, quantidadeLote);
        Map<String, Long> pesos = extrairPesosPorComprador(sku);
        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(linhaEmCentavos, pesos);

        Map<String, BigDecimal> valoresPorComprador = new HashMap<>();
        for (Map.Entry<String, Long> entry : centavosPorComprador.entrySet()) {
            valoresPorComprador.put(entry.getKey(), BigDecimal.valueOf(entry.getValue(), 2));
        }
        return valoresPorComprador;
    }

    private long calcularLinhaEmCentavos(BigDecimal precoUnitario, int quantidade) {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade)).setScale(2, RoundingMode.HALF_EVEN).movePointRight(2).longValueExact();
    }

    private Map<String, Long> extrairPesosPorComprador(String sku) {
        Map<String, Long> pesos = new HashMap<>();
        for (Map.Entry<String, Map<String, Integer>> entry : listas.entrySet()) {
            Integer quantidade = entry.getValue().get(sku);
            if (quantidade != null) {
                pesos.put(entry.getKey(), quantidade.longValue());
            }
        }
        return pesos;
    }
}
