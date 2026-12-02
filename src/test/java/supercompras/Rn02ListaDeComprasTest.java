package supercompras;

import static org.junit.Assert.assertThrows;

import java.util.HashMap;
import java.util.List;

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
    public void rejeitaListaNula() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", null));
    }

    @Test
    public void rejeitaListaVazia() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", new HashMap<>()));
    }
}
