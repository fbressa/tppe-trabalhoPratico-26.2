package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.logging.Logger;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    private static final Logger LOGGER = Logger.getLogger(SistemaCompras.class.getName());
    private static final BigDecimal PRECO_MINIMO = new BigDecimal("0.01");

    private final List<Mercado> mercados;
    private final PedidoRepositorio repo;
    private final Map<String, Map<String, Integer>> listas = new TreeMap<>(); // teste 1 rn10: new LinkedHashMap<> trocado por new TreeMap<>() , o LinkedHashMap guardava as listas na ordem de chegada agora guarda ordenado pela chave,
    static int contador = 0;

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        CompradorId id;
        ListaCompras lista;
        try {
            id = new CompradorId(compradorId);
            lista = new ListaCompras(itens);
            // RN-02: o mesmo comprador não pode enviar uma segunda lista na mesma rodada
            if (listas.containsKey(id.valor())) {
                throw new EntradaInvalidaException("comprador já enviou lista nesta rodada");
            }
        } catch (EntradaInvalidaException e) {
            // RN-02: toda rejeição é registrada uma vez, em uma linha, sem o valor rejeitado
            LOGGER.warning("lista de compras rejeitada: entrada inválida");
            throw e;
        }
        // RN-11: a lista recebida (entrada bruta do usuário) não é registrada em log nem impressa
        listas.put(id.valor(), lista.comoMapa());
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
        Map<String, Integer> loteImutavel = Map.copyOf(lote);
        List<Cotacao> cotacoesValidas = new ArrayList<>();
        for (Mercado m : mercados) {
            Optional<Cotacao> cotacao = cotar(m, loteImutavel);
            if (cotacao.isPresent()) {
                cotacoesValidas.add(cotacao.get());
            } else {
                // RN-04/RN-11: mensagem fixa; o nome do mercado é dado externo e não vai para o log
                LOGGER.warning("mercado desqualificado: cotação inválida");
            }
        }
        if (cotacoesValidas.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado tem cotação válida");
        }
        cotacoesValidas.sort(Comparator.comparing(Cotacao::total).thenComparing(Cotacao::nome));
        // compra com fail-over (RN-08): do mais barato ao mais caro, para no primeiro sucesso
        String nomeVencedor = null;
        Map<String, BigDecimal> melhorPrecos = null;
        BigDecimal freteLote = null;
        String protocolo = null;
        for (Cotacao cotacao : cotacoesValidas) {
            Map<String, BigDecimal> precosDoLote = precosSomenteDoLote(cotacao.precos(), lote);
            Optional<String> protocoloRecebido = tentarComprar(cotacao.mercado(), loteImutavel, precosDoLote);
            if (protocoloRecebido.isPresent()) {
                // RN-04/RN-09: o nome validado na cotação; nome() não é chamado de novo depois da compra
                nomeVencedor = cotacao.nome();
                melhorPrecos = precosDoLote;
                freteLote = cotacao.frete();
                protocolo = protocoloRecebido.get();
                break;
            }
        }
        if (nomeVencedor == null) {
            throw new CompraNaoRealizadaException("nenhum mercado aceitou a compra");
        }
        ResultadoRodada r = new ResultadoRodada();
        r.mercadoVencedor = nomeVencedor;
        r.protocolo = protocolo;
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
                    nomeVencedor,
                    listas.get(c),
                    valoresDoPedidoPorComprador.get(c),
                    subtotaisPorComprador.get(c),
                    fretesPorComprador.get(c));
            totalLote = totalLote.add(p.getTotal());
            r.pedidos.add(p);
            // hoje montar e salvar estão misturados no mesmo laço. separando os dois, você consegue consumir as listas entre a montagem e o salvamento 
        }
        r.totalLote = totalLote.setScale(2, RoundingMode.HALF_EVEN);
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
                            "falha ao salvar pedidos da compra " + protocolo + " no mercado " + nomeVencedor, e);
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

    private record Cotacao(Mercado mercado, String nome, Map<String, BigDecimal> precos, BigDecimal frete, BigDecimal total) {
    }

    private Optional<Cotacao> cotar(Mercado mercado, Map<String, Integer> lote) {
        try {
            String nome = mercado.nome();
            if (nome == null || nome.isBlank()) {
                return Optional.empty();
            }
            Map<String, BigDecimal> recebidos = mercado.cotarPrecosUnitarios(lote);
            if (recebidos == null) {
                return Optional.empty();
            }
            Map<String, BigDecimal> precos = new HashMap<>();
            BigDecimal total = BigDecimal.ZERO;
            for (Map.Entry<String, Integer> item : lote.entrySet()) {
                BigDecimal preco = recebidos.get(item.getKey());
                if (preco == null || preco.compareTo(PRECO_MINIMO) < 0) {
                    return Optional.empty();
                }
                precos.put(item.getKey(), preco);
                total = total.add(arredondar(preco.multiply(BigDecimal.valueOf(item.getValue()))));
            }
            BigDecimal frete = mercado.frete(lote);
            if (frete == null || frete.signum() < 0) {
                return Optional.empty();
            }
            frete = arredondar(frete);
            return Optional.of(new Cotacao(mercado, nome, Map.copyOf(precos), frete, total.add(frete)));
        } catch (MercadoIndisponivelException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static BigDecimal arredondar(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_EVEN);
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
