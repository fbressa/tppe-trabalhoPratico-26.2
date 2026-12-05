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
    public Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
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
        List<Cotacao> cotacoesValidas = new ArrayList<>();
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
            cotacoesValidas.add(new Cotacao(m, precos, total));
        }
        if (cotacoesValidas.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado tem cotação válida");
        }
        cotacoesValidas.sort(Comparator.comparingDouble(Cotacao::total));
        // compra com fail-over (RN-08): do mais barato ao mais caro, para no primeiro sucesso
        Map<String, Integer> loteImutavel = Map.copyOf(lote);
        Mercado vencedor = null;
        Map<String, BigDecimal> melhorPrecos = null;
        String protocolo = null;
        for (Cotacao cotacao : cotacoesValidas) {
            Map<String, BigDecimal> precosDoLote = precosSomenteDoLote(cotacao.precos(), lote);
            Optional<String> protocoloRecebido = tentarComprar(cotacao.mercado(), loteImutavel, precosDoLote);
            if (protocoloRecebido.isPresent()) {
                vencedor = cotacao.mercado();
                melhorPrecos = precosDoLote;
                protocolo = protocoloRecebido.get();
                break;
            }
        }
        if (vencedor == null) {
            throw new CompraNaoRealizadaException("nenhum mercado aceitou a compra");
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
        Map<String, Map<String, BigDecimal>> valoresDoPedidoPorComprador = new HashMap<>();
        Map<String, BigDecimal> subtotaisPorComprador = new HashMap<>();
        for (Map.Entry<String, Map<String, Integer>> entry : listas.entrySet()) {
            String compradorId = entry.getKey();
            Map<String, BigDecimal> valores = calcularValoresDoComprador(entry.getValue(), compradorId, valoresPorSku);
            valoresDoPedidoPorComprador.put(compradorId, valores);
            subtotaisPorComprador.put(compradorId, somarValores(valores));
        }

        Map<String, BigDecimal> fretesPorComprador = repartirFretePorSubtotal(freteLote, subtotaisPorComprador);
        BigDecimal totalLote = BigDecimal.ZERO;
        // divide entre os compradores
        for (String c : compradoresEmOrdem()) {
            Pedido p = montarPedido(
                    c,
                    protocolo,
                    vencedor.nome(),
                    listas.get(c),
                    valoresDoPedidoPorComprador.get(c),
                    subtotaisPorComprador.get(c),
                    fretesPorComprador.get(c));
            totalLote = totalLote.add(p.getTotal());
            r.pedidos.add(p);
            repo.salvar(p);
        }
        r.totalLote = totalLote.setScale(2, RoundingMode.HALF_EVEN);
        listas.clear();
        return r;
    }

    private Pedido montarPedido(
            String compradorId,
            String protocolo,
            String nomeMercado,
            Map<String, Integer> itens,
            Map<String, BigDecimal> valoresPorSku,
            BigDecimal subtotal,
            BigDecimal frete) {
        Pedido p = new Pedido();
        p.setId(protocolo + "-" + compradorId);
        p.setCompradorId(compradorId);
        p.setMercado(nomeMercado);
        p.setProtocolo(protocolo);
        p.setItens(itens);
        p.setValoresPorSku(valoresPorSku);
        p.setSubtotal(subtotal);
        p.setFrete(frete);
        p.setTotal(subtotal.add(frete).setScale(2, RoundingMode.HALF_EVEN));
        return p;
    }

    private Map<String, BigDecimal> calcularValoresDoComprador(
            Map<String, Integer> itensComprador,
            String compradorId,
            Map<String, Map<String, BigDecimal>> valoresPorSku) {
        Map<String, BigDecimal> valores = new HashMap<>();
        for (String sku : itensComprador.keySet()) {
            valores.put(sku, valoresPorSku.get(sku).get(compradorId));
        }
        return valores;
    }

    private BigDecimal somarValores(Map<String, BigDecimal> valores) {
        BigDecimal soma = BigDecimal.ZERO;
        for (BigDecimal valor : valores.values()) {
            soma = soma.add(valor);
        }
        return soma.setScale(2, RoundingMode.HALF_EVEN);
    }

    private Map<String, BigDecimal> repartirFretePorSubtotal(
            BigDecimal freteLote,
            Map<String, BigDecimal> subtotaisPorComprador) {
        long freteEmCentavos = paraCentavos(freteLote);
        Map<String, Long> pesosPorSubtotal = new HashMap<>();
        for (Map.Entry<String, BigDecimal> entry : subtotaisPorComprador.entrySet()) {
            pesosPorSubtotal.put(entry.getKey(), paraCentavos(entry.getValue()));
        }
        return repartirEmReais(freteEmCentavos, pesosPorSubtotal);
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
        long linhaEmCentavos = paraCentavos(precoUnitario.multiply(BigDecimal.valueOf(quantidadeLote)));
        Map<String, Long> pesos = extrairPesosPorComprador(sku);
        return repartirEmReais(linhaEmCentavos, pesos);
    }

    private Map<String, BigDecimal> repartirEmReais(long totalEmCentavos, Map<String, Long> pesos) {
        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(totalEmCentavos, pesos);
        Map<String, BigDecimal> valoresPorComprador = new HashMap<>();
        for (Map.Entry<String, Long> entry : centavosPorComprador.entrySet()) {
            valoresPorComprador.put(entry.getKey(), BigDecimal.valueOf(entry.getValue(), 2));
        }
        return valoresPorComprador;
    }

    private long paraCentavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_EVEN).movePointRight(2).longValueExact();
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

    private List<String> compradoresEmOrdem() {
        List<String> compradores = new ArrayList<>(listas.keySet());
        Collections.sort(compradores);
        return compradores;
    }

    private record Cotacao(Mercado mercado, Map<String, BigDecimal> precos, double total) {
    }

    private Optional<String> tentarComprar(Mercado mercado, Map<String, Integer> lote,
            Map<String, BigDecimal> precos) {
        try {
            String protocolo = mercado.comprar(lote, precos);
            if (protocolo == null || protocolo.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(protocolo);
        } catch (MercadoIndisponivelException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private Map<String, BigDecimal> precosSomenteDoLote(Map<String, BigDecimal> precos, Map<String, Integer> lote) {
        Map<String, BigDecimal> somenteDoLote = new HashMap<>();
        for (String sku : lote.keySet()) {
            BigDecimal preco = precos.get(sku);
            if (preco != null) {
                somenteDoLote.put(sku, preco);
            }
        }
        return Map.copyOf(somenteDoLote);
    }
}
