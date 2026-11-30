package supercompras;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CaracterizacaoCompraTest {

    // Verifica que o frete total é dividido igualmente entre os compradores,
    // independentemente da quantidade de itens que cada um pediu.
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

    // Registra o comportamento atual em que os valores monetários (por SKU,
    // subtotal, frete, total e totalLote) saem com apenas uma casa decimal.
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
}