package supercompras;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CaracterizacaoCotacaoTest {

    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }

    @Test
    public void loteSomaAsQuantidadesDosCompradores() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("bia", lista("LEI-0001", 3));
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(5), mercado.loteRecebido.get("LEI-0001"));
    }

    @Test
    public void loteEntregueAoMercadoPodeSerAlterado() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();
        mercado.loteRecebido.put("XXX-0000", 1);

        assertEquals(Integer.valueOf(1), mercado.loteRecebido.get("XXX-0000"));
    }

    @Test
    public void escolhaDoMercadoIgnoraOFrete() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("100.00");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.10").comFrete("0");
        SistemaCompras sistema = new SistemaCompras(List.of(b, a), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("A", sistema.fecharRodada().getMercadoVencedor());
    }

    @Test
    public void mercadoSemOItemVenceEOSistemaQuebra() {
        MercadoFalso semItem = new MercadoFalso("A");
        MercadoFalso comItem = new MercadoFalso("B").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(comItem, semItem), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        try {
            sistema.fecharRodada();
            fail("deveria lançar NullPointerException");
        } catch (NullPointerException esperado) {
        }
    }
}
