package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * RN-01: identificador de comprador.
 * Formato obrigatório: [a-z0-9][a-z0-9_.-]{2,29}, casando o texto inteiro.
 * Identificador inválido lança EntradaInvalidaException.
 */
public class Rn01IdentificadorCompradorTest {

    private SistemaCompras sistema;

    @Before
    public void prepara() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
    }

    private static Map<String, Integer> listaValida() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);
        return itens;
    }

    @Test
    public void rejeitaIdentificadorNulo() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista(null, listaValida()));
    }

    @Test
    public void rejeitaIdentificadorVazio() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("", listaValida()));
    }

    @Test
    public void rejeitaIdentificadorComMenosDeTresCaracteres() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("an", listaValida()));
    }

    @Test
    public void rejeitaIdentificadorComMaisDeTrintaCaracteres() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("a".repeat(31), listaValida()));
    }

    @Test
    public void aceitaIdentificadorComTresCaracteres() {
        assertAceito("ana");
    }

    @Test
    public void aceitaIdentificadorComTrintaCaracteres() {
        assertAceito("a".repeat(30));
    }

    @Test
    public void aceitaIdentificadorComQualquerTamanhoEntreTresETrinta() {
        for (int tamanho = 3; tamanho <= 30; tamanho++) {
            assertAceito("a".repeat(tamanho));
        }
    }

    @Test
    public void rejeitaIdentificadorComLetraMaiuscula() {
        assertIdRejeitado("Ana");
    }

    @Test
    public void rejeitaIdentificadorQueComecaComUnderscore() {
        assertIdRejeitado("_ana");
    }

    @Test
    public void rejeitaIdentificadorComEspaco() {
        assertIdRejeitado("ana maria");
    }

    @Test
    public void rejeitaIdentificadorComAcento() {
        assertIdRejeitado("jo\u00e3o");
    }

    @Test
    public void rejeitaIdentificadorComQuebraDeLinhaNoFim() {
        assertIdRejeitado("ana\n");
    }

    @Test
    public void rejeitaIdentificadorComDigitosArabesIndicos() {
        assertIdRejeitado("\u0661\u0662\u0663");
    }

    @Test
    public void rejeitaIdentificadorComLetraCirilica() {
        assertIdRejeitado("\u0430na");
    }

    /** O identificador é rejeitado: receberLista lança EntradaInvalidaException. */
    private void assertIdRejeitado(String compradorId) {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista(compradorId, listaValida()));
    }

    /** O identificador é aceito: a lista é guardada e gera um pedido com esse comprador. */
    private static void assertAceito(String compradorId) {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista(compradorId, listaValida());
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("tamanho " + compradorId.length(),
                compradorId, resultado.getPedidos().get(0).getCompradorId());
    }
}
