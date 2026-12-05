package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class DivisorMaiorRestoTest {
    @Test
    public void reparteMilCentavosEntrePesosUmDoisQuatro() {
        Map<String, Long> pesosPorComprador = new HashMap<>();

        pesosPorComprador.put("ana", 1L);
        pesosPorComprador.put("bia", 2L);
        pesosPorComprador.put("caio", 4L);

        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(1000L, pesosPorComprador);

        assertEquals(Long.valueOf(143), centavosPorComprador.get("ana"));
        assertEquals(Long.valueOf(286), centavosPorComprador.get("bia"));
        assertEquals(Long.valueOf(571), centavosPorComprador.get("caio"));
    }

    @Test
    public void empateDosRestosVaiParaOrdemAlfabetica() {
        Map<String, Long> pesosPorComprador = new HashMap<>();

        pesosPorComprador.put("ana", 1L);
        pesosPorComprador.put("bia", 1L);
        pesosPorComprador.put("caio", 1L);

        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(1000L, pesosPorComprador);

        assertEquals(Long.valueOf(334), centavosPorComprador.get("ana"));
        assertEquals(Long.valueOf(333), centavosPorComprador.get("bia"));
        assertEquals(Long.valueOf(333), centavosPorComprador.get("caio"));
    }

    // Quando a soma dos pesos é zero, não deve lançar ArithmeticException
    @Test
    public void reparteQuandoSomaDosPesosEhZero() {
        Map<String, Long> pesosPorComprador = new HashMap<>();
        pesosPorComprador.put("ana", 0L);
        pesosPorComprador.put("bia", 0L);

        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(0L, pesosPorComprador);

        assertEquals(Long.valueOf(0), centavosPorComprador.get("ana"));
        assertEquals(Long.valueOf(0), centavosPorComprador.get("bia"));
    }

    //A linha do lote do SKU (arredondar(preço * quantidade do lote)) deve ser repartida proporcionalmente à quantidade pedida por cada comprador usando o método do maior resto, sem criar nem perder centavos.
    @Test
    public void valorPorSkuEhRepartidoProporcionalmenteAQuantidadePedida() {
        MercadoFalso mercado = new MercadoFalso("A")
                .comPreco("LEI-0001", "1.005")
                .comFrete("0.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 1);
        Map<String, Integer> daBia = new HashMap<>();
        daBia.put("LEI-0001", 1);
        sistema.receberLista("ana", daAna);
        sistema.receberLista("bia", daBia);

        ResultadoRodada resultado = sistema.fecharRodada();

        Pedido pedidoAna = resultado.getPedidos().get(0);
        Pedido pedidoBia = resultado.getPedidos().get(1);

        assertEquals(new BigDecimal("1.01"), pedidoAna.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("1.00"), pedidoBia.getValoresPorSku().get("LEI-0001"));
    }

    // TDD (Red): RN-07.3 — o frete do mercado vencedor deve ser repartido proporcionalmente ao subtotal de cada comprador usando o método do maior resto.
    @Test
    public void freteEhRepartidoProporcionalmenteAoSubtotal() {
        MercadoFalso mercado = new MercadoFalso("A")
                .comPreco("LEI-0001", "1.00")
                .comFrete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> daAna = new HashMap<>();
        daAna.put("LEI-0001", 1);
        Map<String, Integer> daBia = new HashMap<>();
        daBia.put("LEI-0001", 3);
        sistema.receberLista("ana", daAna);
        sistema.receberLista("bia", daBia);

        ResultadoRodada resultado = sistema.fecharRodada();

        Pedido pedidoAna = resultado.getPedidos().get(0);
        Pedido pedidoBia = resultado.getPedidos().get(1);

        assertEquals(new BigDecimal("2.50"), pedidoAna.getFrete());
        assertEquals(new BigDecimal("7.50"), pedidoBia.getFrete());
    }

}
