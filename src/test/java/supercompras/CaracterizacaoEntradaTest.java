package supercompras;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

/**
 * Testes de caracterização de SistemaCompras.receberLista.
 *
 * Registram o comportamento ATUAL do legado, mesmo quando ele contraria RN-01 e RN-02.
 * Observam apenas o comportamento público (fecharRodada, getPedidos e o que o
 * MercadoFalso recebeu), nunca campos internos, para sobreviver à refatoração.
 */
public class CaracterizacaoEntradaTest {

    private MercadoFalso mercado;
    private SistemaCompras sistema;

    @Before
    public void prepara() {
        mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
    }

    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }

    // 1
    // Registra o comportamento do legado antes da RN-02: a segunda lista do mesmo comprador
    // substituía a primeira. Desde a RN-02 ela é rejeitada com EntradaInvalidaException
    // (ver Rn02ListaDeComprasTest.rejeitaSegundaListaDoMesmoCompradorNaRodada), então este
    // teste não vale mais. Fica ignorado apenas como documentação do comportamento antigo.
    @Ignore("comportamento do legado substituído pela RN-02: segunda lista agora é rejeitada")
    @Test
    public void segundaListaDoMesmoCompradorSubstituiAPrimeira() {
        sistema.receberLista("ana", lista("LEI-0001", 1));
        sistema.receberLista("ana", lista("LEI-0001", 5));
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(5), mercado.loteRecebido.get("LEI-0001"));
    }

    // 2
    // Registra o comportamento do legado antes da RN-02: a lista nula era descartada em
    // silêncio. Desde a RN-02 ela é rejeitada com EntradaInvalidaException
    // (ver Rn02ListaDeComprasTest.rejeitaListaNula), então este teste não vale mais.
    // Fica ignorado apenas como documentação do comportamento antigo.
    @Ignore("comportamento do legado substituído pela RN-02: lista nula agora é rejeitada")
    @Test
    public void listaNulaEhIgnoradaSemErro() {
        sistema.receberLista("ana", null);
        sistema.receberLista("bia", lista("LEI-0001", 2));
        ResultadoRodada resultado = sistema.fecharRodada();

        List<Pedido> pedidos = resultado.getPedidos();
        assertEquals(1, pedidos.size());
        assertEquals("bia", pedidos.get(0).getCompradorId());
    }

    // 3
    @Test
    public void rejeitaIdentificadorInvalido() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ANA COM ESPAÇO", lista("LEI-0001", 2)));
    }

    // 4
    // Registra o comportamento do legado antes da RN-02: SKU e quantidade inválidos eram
    // aceitos. Desde a RN-02 o SKU "x" é rejeitado com EntradaInvalidaException
    // (ver Rn02ListaDeComprasTest.rejeitaSkuForaDoFormato), então este teste não vale mais.
    // Fica ignorado apenas como documentação do comportamento antigo.
    @Ignore("comportamento do legado substituído pela RN-02: SKU fora do formato agora é rejeitado")
    @Test
    public void aceitaSkuEQuantidadeInvalidos() {
        mercado.comPreco("x", "1.00");

        sistema.receberLista("ana", lista("x", 0));
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(0), mercado.loteRecebido.get("x"));
    }

    // 5
    // Registra o comportamento do legado antes da cópia defensiva: o sistema guardava o
    // mesmo mapa recebido, e alterações do chamador depois do envio chegavam ao lote.
    // Agora a lista é copiada na entrada (ver alterarMapaDepoisDeEnviarNaoAfetaOLote),
    // então este teste não vale mais. Fica ignorado apenas como documentação.
    @Ignore("comportamento do legado substituído: a lista agora é copiada na entrada")
    @Test
    public void guardaOMesmoMapaRecebidoSemCopia() {
        Map<String, Integer> itens = lista("LEI-0001", 2);
        sistema.receberLista("ana", itens);

        itens.put("LEI-0001", 99);
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(99), mercado.loteRecebido.get("LEI-0001"));
    }

    @Test
    public void alterarMapaDepoisDeEnviarNaoAfetaOLote() {
        Map<String, Integer> itens = lista("LEI-0001", 2);
        sistema.receberLista("ana", itens);

        itens.put("LEI-0001", 99);
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(2), mercado.loteRecebido.get("LEI-0001"));
    }
}
