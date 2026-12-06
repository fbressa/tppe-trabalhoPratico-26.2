package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class Rn12ImutabilidadeTest {

    private ResultadoRodada resultadoComUmPedido() {
        MercadoFalso mercado = new MercadoFalso("MercadoA").comPreco("LEI-0001", "1.00");
        List<Mercado> mercados = new ArrayList<>();
        mercados.add(mercado);
        SistemaCompras sistema = new SistemaCompras(mercados, new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        return sistema.fecharRodada();
    }

    @Test
    public void listaDePedidosDoResultadoEhImutavel() {
        ResultadoRodada resultado = resultadoComUmPedido();

        assertThrows(UnsupportedOperationException.class, () -> resultado.getPedidos().clear());
        assertThrows(UnsupportedOperationException.class, () -> resultado.getPedidos().add(new Pedido()));
        assertEquals(1, resultado.getPedidos().size());
    }

    @Test
    public void itensDoPedidoSaoImutaveis() {
        Pedido pedido = resultadoComUmPedido().getPedidos().get(0);

        assertThrows(UnsupportedOperationException.class, () -> pedido.getItens().put("OUTRO-0001", 9));
        assertThrows(UnsupportedOperationException.class, () -> pedido.getItens().clear());
        assertEquals(Integer.valueOf(1), pedido.getItens().get("LEI-0001"));
    }

    @Test
    public void valoresPorSkuDoPedidoSaoImutaveis() {
        Pedido pedido = resultadoComUmPedido().getPedidos().get(0);

        assertThrows(UnsupportedOperationException.class,
                () -> pedido.getValoresPorSku().put("LEI-0001", BigDecimal.ZERO));
        assertThrows(UnsupportedOperationException.class, () -> pedido.getValoresPorSku().clear());
        assertEquals(new BigDecimal("1.00"), pedido.getValoresPorSku().get("LEI-0001"));
    }

    @Test
    public void alterarMapaEntregueAoPedidoDepoisNaoAfetaOPedido() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        Map<String, BigDecimal> valores = new HashMap<>();
        valores.put("LEI-0001", new BigDecimal("1.00"));
        Pedido pedido = new Pedido();
        pedido.setItens(itens);
        pedido.setValoresPorSku(valores);

        itens.put("LEI-0001", 999);
        itens.put("INTRUSO-1", 1);
        valores.put("LEI-0001", new BigDecimal("0.00"));

        assertEquals(1, pedido.getItens().size());
        assertEquals(Integer.valueOf(1), pedido.getItens().get("LEI-0001"));
        assertEquals(new BigDecimal("1.00"), pedido.getValoresPorSku().get("LEI-0001"));
    }
}