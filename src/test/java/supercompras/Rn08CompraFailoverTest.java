package supercompras;
import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Rn08CompraFailoverTest {

private static Map<String, Integer> umLeite() {
        Map<String, Integer> lista = new HashMap<>();
        lista.put("LEI-0001", 1);
        return lista;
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
}
