package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Rn05TotalMercadoTest {

    @Test
    public void freteEntraNaEscolhaDoMercado() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("100.00");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.10").comFrete("0");
        SistemaCompras sistema = new SistemaCompras(List.of(a, b), new RepositorioEmMemoria());

        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        sistema.receberLista("ana", itens);

        assertEquals("B", sistema.fecharRodada().getMercadoVencedor());
    }

    @Test
    public void arredondaCadaLinhaEOFreteComHalfEven() {
        MercadoFalso mercado = new MercadoFalso("A")
                .comPreco("LEI-0001", "0.125")
                .comPreco("LEI-0002", "0.125")
                .comFrete("0.125");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        itens.put("LEI-0002", 1);
        sistema.receberLista("ana", itens);

        assertEquals(new BigDecimal("0.36"), sistema.fecharRodada().getTotalLote());
    }
}
