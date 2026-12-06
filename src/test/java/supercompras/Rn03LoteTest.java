package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class Rn03LoteTest {

    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }

    @Test
    public void loteEntregueAoMercadoEhImutavel() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        sistema.receberLista("ana", lista("LEI-0001", 2));

        sistema.fecharRodada();

        assertThrows(UnsupportedOperationException.class, () -> mercado.loteRecebido.put("XXX-0000", 1));
    }

    @Test
    public void mercadoQueTentaAlterarOLoteEhDesqualificado() {
        MercadoFalso sabotador = new MercadoFalso("A") {
            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                    throws MercadoIndisponivelException {
                itens.put("LEI-0001", 1000);
                return super.cotarPrecosUnitarios(itens);
            }
        }.comPreco("LEI-0001", "1.00");
        MercadoFalso honesto = new MercadoFalso("B").comPreco("LEI-0001", "2.00");
        SistemaCompras sistema = new SistemaCompras(List.of(sabotador, honesto), new RepositorioEmMemoria());
        sistema.receberLista("ana", lista("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(Integer.valueOf(2), honesto.loteRecebido.get("LEI-0001"));
    }
}
