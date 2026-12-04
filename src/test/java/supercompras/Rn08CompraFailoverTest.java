package supercompras;
import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.util.Set;

import org.junit.Test;

public class Rn08CompraFailoverTest {

private static Map<String, Integer> umLeite() {
        Map<String, Integer> lista = new HashMap<>();
        lista.put("LEI-0001", 1);
        return lista;
    }
        private static class MercadoQueGuardaOLoteDaCompra extends MercadoFalso {
        Map<String, Integer> loteRecebidoNaCompra;

        MercadoQueGuardaOLoteDaCompra(String nome) {
            super(nome);
        }

        @Override
        public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios)
                throws MercadoIndisponivelException {
            loteRecebidoNaCompra = itens;
            return super.comprar(itens, precosUnitarios);
        }
    }

    @Test
    public void seOMaisBaratoFalhaCompraNoSegundoMaisBarato() {
        MercadoFalso c = new MercadoFalso("C").comPreco("LEI-0001", "5.00").comFrete("30").comProtocolo("PROTO-C");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20").comProtocolo("PROTO-A");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoComprar(new MercadoIndisponivelException("fora do ar"));
        SistemaCompras sistema = new SistemaCompras(List.of(c, a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("A", resultado.getMercadoVencedor());
        assertEquals("PROTO-A", resultado.getProtocolo());
        assertEquals(1, b.vezesQueComprou);
        assertEquals(1, a.vezesQueComprou);
        assertEquals(0, c.vezesQueComprou);
    }

    @Test
    public void runtimeExceptionNaCompraTambemPassaParaOProximo() {
        MercadoFalso c = new MercadoFalso("C").comPreco("LEI-0001", "5.00").comFrete("30").comProtocolo("PROTO-C");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20").comProtocolo("PROTO-A");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoComprar(new RuntimeException("erro inesperado"));
        SistemaCompras sistema = new SistemaCompras(List.of(c, a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("A", resultado.getMercadoVencedor());
        assertEquals(0, c.vezesQueComprou);
    }

    @Test
    public void protocoloNuloContaComoFalhaEPassaParaOProximo() {
        MercadoFalso c = new MercadoFalso("C").comPreco("LEI-0001", "5.00").comFrete("30").comProtocolo("PROTO-C");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20").comProtocolo("PROTO-A");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10").comProtocolo(null);
        SistemaCompras sistema = new SistemaCompras(List.of(c, a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("A", resultado.getMercadoVencedor());
        assertEquals("PROTO-A", resultado.getProtocolo());
    }

    @Test
    public void protocoloEmBrancoContaComoFalhaEPassaParaOProximo() {
        MercadoFalso c = new MercadoFalso("C").comPreco("LEI-0001", "5.00").comFrete("30").comProtocolo("PROTO-C");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20").comProtocolo("PROTO-A");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10").comProtocolo("   ");
        SistemaCompras sistema = new SistemaCompras(List.of(c, a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("A", resultado.getMercadoVencedor());
        assertEquals("PROTO-A", resultado.getProtocolo());
    }
    @Test
    public void nenhumaCotacaoValidaLancaSemCotacaoValida() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        assertThrows(SemCotacaoValidaException.class, () -> sistema.fecharRodada());

        assertEquals(0, a.vezesQueComprou);
        assertEquals(0, b.vezesQueComprou);
    }

    @Test
    public void todasAsComprasFalhamLancaCompraNaoRealizada() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20")
                .falhandoAoComprar(new MercadoIndisponivelException("fora do ar"));
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoComprar(new RuntimeException("erro inesperado"));
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        assertThrows(CompraNaoRealizadaException.class, () -> sistema.fecharRodada());

        assertEquals(1, a.vezesQueComprou);
        assertEquals(1, b.vezesQueComprou);
    }

    @Test
    public void depoisDeSemCotacaoValidaAsListasContinuamPendentes() {
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        SistemaCompras sistema = new SistemaCompras(List.of(b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());
        assertThrows(SemCotacaoValidaException.class, () -> sistema.fecharRodada());

        b.falhandoAoCotar(null);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(1, resultado.getPedidos().size());
        assertEquals("ana", resultado.getPedidos().get(0).getCompradorId());
    }

    @Test
    public void depoisDeCompraNaoRealizadaAsListasContinuamPendentes() {
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoComprar(new MercadoIndisponivelException("fora do ar"));
        SistemaCompras sistema = new SistemaCompras(List.of(b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());
        assertThrows(CompraNaoRealizadaException.class, () -> sistema.fecharRodada());

        b.falhandoAoComprar(null);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(1, resultado.getPedidos().size());
        assertEquals("ana", resultado.getPedidos().get(0).getCompradorId());
    }
    @Test
    public void errorNaCompraPropagaENaoTentaOutroMercado() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "3.00").comFrete("20");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10")
                .falhandoAoComprar(new StackOverflowError("simulado"));
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        assertThrows(StackOverflowError.class, () -> sistema.fecharRodada());

        assertEquals(0, a.vezesQueComprou);
    }

    @Test
    public void loteEntregueAoComprarEhImutavel() {
        MercadoQueGuardaOLoteDaCompra b = new MercadoQueGuardaOLoteDaCompra("B");
        b.comPreco("LEI-0001", "1.00").comFrete("10");
        SistemaCompras sistema = new SistemaCompras(List.of(b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        sistema.fecharRodada();

        assertThrows(UnsupportedOperationException.class,
                () -> b.loteRecebidoNaCompra.put("LEI-0001", 99));
    }

    @Test
    public void precosEntreguesAoComprarSaoImutaveis() {
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("10");
        SistemaCompras sistema = new SistemaCompras(List.of(b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        sistema.fecharRodada();

        assertThrows(UnsupportedOperationException.class,
                () -> b.precosRecebidosNaCompra.put("LEI-0001", new BigDecimal("0.01")));
    }

    @Test
    public void precosEntreguesAoComprarSoTemOsSkusDoLote() {
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comPreco("ARR-0001", "20.00")
                .comFrete("10");
        SistemaCompras sistema = new SistemaCompras(List.of(b), new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        sistema.fecharRodada();

        assertEquals(Set.of("LEI-0001"), b.precosRecebidosNaCompra.keySet());
    }
}
