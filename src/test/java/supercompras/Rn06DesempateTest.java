package supercompras;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Rn06DesempateTest {

    private static String vencedor(List<Mercado> mercados) {
        SistemaCompras sistema = new SistemaCompras(mercados, new RepositorioEmMemoria());
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        return sistema.fecharRodada().getMercadoVencedor();
    }

    @Test
    public void noEmpateVenceOMenorNomeMesmoSendoOUltimoDaLista() {
        MercadoFalso z = new MercadoFalso("Z").comPreco("LEI-0001", "1.00");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00");

        assertEquals("A", vencedor(List.of(z, a)));
    }

    @Test
    public void empateEhNoTotalComFreteJaArredondado() {
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.00").comFrete("0.501");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.004").comFrete("0.50");

        assertEquals("A", vencedor(List.of(b, a)));
    }

    @Test
    public void comparacaoUsaStringCompareTo() {
        MercadoFalso minusculo = new MercadoFalso("a").comPreco("LEI-0001", "1.00");
        MercadoFalso maiusculo = new MercadoFalso("B").comPreco("LEI-0001", "1.00");

        assertEquals("B", vencedor(List.of(minusculo, maiusculo)));
    }
}
