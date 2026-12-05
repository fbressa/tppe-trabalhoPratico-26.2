package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CaracterizacaoCompraTest {

    // Verifica que o frete total é dividido igualmente entre os compradores,
    // independentemente da quantidade de itens que cada um pediu.
    /* 
    @Test
    public void freteEDivididoIgualmenteEntreOsCompradores() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 1);
        Map<String, Integer> daBia = new HashMap<>();
        daBia.put("LEI-0001", 9);
        sistema.receberLista("ana", daAna);
        sistema.receberLista("bia", daBia);

        ResultadoRodada resultado = sistema.fecharRodada();

        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals("5.0", pedido.getFrete().toString());
        }
    }
    */

    // Registra o comportamento atual em que os valores monetários (por SKU,
    // subtotal, frete, total e totalLote) saem com apenas uma casa decimal.
    /*  Teste do sistema Legado
    @Test
    public void valoresSaemComUmaCasaDecimal() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "4.50").comFrete("0.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 2);
        sistema.receberLista("ana", daAna);

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        Pedido pedido = resultado.getPedidos().get(0);
        assertEquals("9.0", pedido.getValoresPorSku().get("LEI-0001").toString());
        assertEquals("9.0", pedido.getSubtotal().toString());
        assertEquals("0.0", pedido.getFrete().toString());
        assertEquals("9.0", pedido.getTotal().toString());
        assertEquals("9.0", resultado.getTotalLote().toString());
    }
    */


    // Atualizado na RN-08: se a compra no mercado mais barato ("A") falhar com
    // MercadoIndisponivelException, o sistema tenta o próximo ("B") e compra nele.
    @Test
    public void seACompraFalhaTentaOProximoMercado() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("x"));
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "5.00");
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 2);
        sistema.receberLista("ana", daAna);

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, a.vezesQueComprou);
        assertEquals(1, b.vezesQueComprou);
        assertEquals("PROTO-1", resultado.getProtocolo());
    }

    // Atualizado na RN-08: quando a compra falha no mais barato, o protocolo da
    // rodada e do pedido vêm do mercado que aceitou a compra ("PROTO-1-ana").
    @Test
    public void compraFalhandoUsaOProtocoloDoMercadoQueAceitou() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("x"));
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "5.00");
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 2);
        sistema.receberLista("ana", daAna);

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(1, resultado.getPedidos().size());
        assertEquals("PROTO-1", resultado.getPedidos().get(0).getProtocolo());
        assertEquals("PROTO-1-ana", resultado.getPedidos().get(0).getId());
    }

    // Atualizado na RN-08: o mapa de preços entregue ao método comprar() é
    // imutável: alterar mercado.precosRecebidosNaCompra lança exceção.
    @Test
    public void precosEntreguesAComprarNaoPodemSerAlterados() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 2);
        sistema.receberLista("ana", daAna);

        sistema.fecharRodada();

        assertThrows(UnsupportedOperationException.class,
                () -> mercado.precosRecebidosNaCompra.put("XXX-0000", BigDecimal.ONE));
    }

    /*
    @Test
    public void freteDivididoPorTresPerdeUmCentavo() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 1);
        Map<String, Integer> daBia = new HashMap<>();
        daBia.put("LEI-0001", 1);
        Map<String, Integer> doCaio = new HashMap<>();
        doCaio.put("LEI-0001", 1);
        sistema.receberLista("ana", daAna);
        sistema.receberLista("bia", daBia);
        sistema.receberLista("caio", doCaio);

        ResultadoRodada resultado = sistema.fecharRodada();

        BigDecimal somaDosFretes = BigDecimal.ZERO;
        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals("3.33", pedido.getFrete().toString());
            somaDosFretes = somaDosFretes.add(pedido.getFrete());
        }
        assertEquals(new BigDecimal("9.99"), somaDosFretes);
    }
     */

}