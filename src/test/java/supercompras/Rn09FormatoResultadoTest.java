package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Rn09FormatoResultadoTest {

    private static Map<String, Integer> lista(String sku, int quantidade) {
        Map<String, Integer> lista = new HashMap<>();
        lista.put(sku, quantidade);
        return lista;
    }

    private static ResultadoRodada rodadaComCompradoresForaDeOrdem() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "5").comFrete("10").comProtocolo("PROTO-A");
        SistemaCompras sistema = new SistemaCompras(List.of(a), new RepositorioEmMemoria());
        sistema.receberLista("caio", lista("LEI-0001", 1));
        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("bia", lista("LEI-0001", 3));
        return sistema.fecharRodada();
    }

    @Test
    public void pedidosVemOrdenadosPorComprador() {
        List<Pedido> pedidos = rodadaComCompradoresForaDeOrdem().getPedidos();

        assertEquals("ana", pedidos.get(0).getCompradorId());
        assertEquals("bia", pedidos.get(1).getCompradorId());
        assertEquals("caio", pedidos.get(2).getCompradorId());
    }

    @Test
    public void idDoPedidoEhProtocoloHifenComprador() {
        for (Pedido pedido : rodadaComCompradoresForaDeOrdem().getPedidos()) {
            assertEquals("PROTO-A-" + pedido.getCompradorId(), pedido.getId());
        }
    }

    @Test
    public void todosOsValoresTemEscalaDois() {
        ResultadoRodada resultado = rodadaComCompradoresForaDeOrdem();

        assertEquals(new BigDecimal("40.00"), resultado.getTotalLote());
        for (Pedido pedido : resultado.getPedidos()) {
            assertEquals(2, pedido.getSubtotal().scale());
            assertEquals(2, pedido.getFrete().scale());
            assertEquals(2, pedido.getTotal().scale());
            for (BigDecimal valor : pedido.getValoresPorSku().values()) {
                assertEquals(2, valor.scale());
            }
        }
    }

    @Test
    public void totalDoPedidoEhSubtotalMaisFrete() {
        for (Pedido pedido : rodadaComCompradoresForaDeOrdem().getPedidos()) {
            BigDecimal somaDosValores = BigDecimal.ZERO;
            for (BigDecimal valor : pedido.getValoresPorSku().values()) {
                somaDosValores = somaDosValores.add(valor);
            }
            assertEquals(somaDosValores, pedido.getSubtotal());
            assertEquals(pedido.getSubtotal().add(pedido.getFrete()), pedido.getTotal());
        }
    }
}
