package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * RN-02: lista de compras.
 * SKU -> quantidade; SKU no formato AAA-9999; quantidade de 1 a 999; de 1 a 20 itens;
 * uma lista por comprador por rodada. Entrada inválida lança EntradaInvalidaException
 * e não deixa rastro.
 */
public class Rn02ListaDeComprasTest {

    private SistemaCompras sistema;

    @Before
    public void prepara() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
    }

    @Test
    public void rejeitaSegundaListaDoMesmoCompradorNaRodada() {
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("LEI-0001", 5)));
    }

    @Test
    public void listaRejeitadaNaoOcupaOComprador() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("LEI-0001", 0)));

        assertAceitaDepoisDaRejeicao();
    }

    /** Depois de uma rejeição, "ana" continua livre: uma lista válida é aceita e vira pedido. */
    private void assertAceitaDepoisDaRejeicao() {
        sistema.receberLista("ana", Map.of("LEI-0001", 2));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertEquals(Map.of("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    @Test
    public void rejeitaListaNula() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", null));
    }

    @Test
    public void rejeitaListaVazia() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", new HashMap<>()));
    }

    @Test
    public void rejeitaListaComMaisDeVinteItens() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", listaComItens(21)));
    }

    @Test
    public void rejeitaSkuNulo() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(null, 1);

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", itens));
    }

    @Test
    public void rejeitaSkuForaDoFormato() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("leite", 1);

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", itens));
    }

    @Test
    public void rejeitaSkuComMenosDeTresLetrasAntesDoHifen() {
        assertRejeitaSku("LE-0001");
    }

    @Test
    public void rejeitaSkuComMaisDeTresLetrasAntesDoHifen() {
        assertRejeitaSku("LEIT-0001");
    }

    @Test
    public void rejeitaSkuSemHifen() {
        assertRejeitaSku("LEI0001");
    }

    @Test
    public void rejeitaSkuComMenosDeQuatroDigitosDepoisDoHifen() {
        assertRejeitaSku("LEI-001");
    }

    @Test
    public void rejeitaSkuComMaisDeQuatroDigitosDepoisDoHifen() {
        assertRejeitaSku("LEI-00001");
    }

    @Test
    public void rejeitaSkuComLetrasDepoisDoHifen() {
        assertRejeitaSku("LEI-ABCD");
    }

    @Test
    public void rejeitaSkuComDigitosAntesDoHifen() {
        assertRejeitaSku("123-0001");
    }

    @Test
    public void rejeitaQuantidadeNula() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", null);

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", itens));
    }

    /** A lista com este único SKU (quantidade válida) é rejeitada. */
    private void assertRejeitaSku(String sku) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, 1);

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", itens));
    }

    @Test
    public void aceitaListaComUmItem() {
        assertAceita(listaComItens(1));
    }

    @Test
    public void aceitaListaComVinteItens() {
        assertAceita(listaComItens(20));
    }

    @Test
    public void rejeitaQuantidadeZero() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("LEI-0001", 0)));
    }

    @Test
    public void rejeitaQuantidadeMil() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", Map.of("LEI-0001", 1000)));
    }

    @Test
    public void aceitaQuantidadeUm() {
        assertAceita(Map.of("LEI-0001", 1));
    }

    @Test
    public void aceitaQuantidadeNovecentosENoventaENove() {
        assertAceita(Map.of("LEI-0001", 999));
    }

    /** Lista com n SKUs válidos e distintos (LEI-0001, LEI-0002, ...), quantidade 1 cada. */
    private static Map<String, Integer> listaComItens(int n) {
        Map<String, Integer> itens = new HashMap<>();
        for (int i = 1; i <= n; i++) {
            itens.put(String.format("LEI-%04d", i), 1);
        }
        return itens;
    }

    /** A lista é aceita: gera um pedido com exatamente os mesmos itens. */
    private static void assertAceita(Map<String, Integer> itens) {
        MercadoFalso mercado = new MercadoFalso("A");
        for (String sku : itens.keySet()) {
            mercado.comPreco(sku, "1.00");
        }
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(itens, resultado.getPedidos().get(0).getItens());
    }
}
