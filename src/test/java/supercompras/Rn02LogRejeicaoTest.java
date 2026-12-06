package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * RN-01/RN-02: toda rejeição de entrada em receberLista é registrada em log
 * (java.util.logging), nível WARNING, em uma linha e sem o valor rejeitado.
 * Uma lista válida não escreve nada em System.out nem no log.
 *
 * Como a suíte do professor, observa os logs por um Handler anexado ao logger raiz.
 */
public class Rn02LogRejeicaoTest {

    private final List<LogRecord> registros = new ArrayList<>();
    private final SimpleFormatter formatador = new SimpleFormatter();
    private final Handler capturador = new Handler() {
        @Override
        public void publish(LogRecord registro) {
            registros.add(registro);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    private SistemaCompras sistema;

    @Before
    public void prepara() {
        capturador.setLevel(Level.ALL);
        Logger.getLogger("").addHandler(capturador);
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
    }

    @After
    public void limpa() {
        Logger.getLogger("").removeHandler(capturador);
    }

    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }

    @Test
    public void identificadorInvalidoEhRegistradoSemOValor() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ID_Invalido_XYZ", lista("LEI-0001", 1)));

        assertUmaRejeicaoRegistradaSem("ID_Invalido_XYZ");
    }

    @Test
    public void skuInvalidoEhRegistradoSemOValor() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", lista("sku_ruim_123", 1)));

        assertUmaRejeicaoRegistradaSem("sku_ruim_123");
    }

    @Test
    public void listaNulaEhRegistradaSemOValor() {
        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("ana", null));

        assertUmaRejeicaoRegistradaSem("null");
    }

    @Test
    public void segundaListaDoMesmoCompradorEhRegistradaSemOValor() {
        sistema.receberLista("comprador_dup_42", lista("LEI-0001", 1));

        assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista("comprador_dup_42", lista("LEI-0001", 2)));

        assertUmaRejeicaoRegistradaSem("comprador_dup_42");
    }

    @Test
    public void listaValidaNaoEscreveEmSystemOutNemNoLog() {
        PrintStream saidaOriginal = System.out;
        ByteArrayOutputStream saidaCapturada = new ByteArrayOutputStream();
        System.setOut(new PrintStream(saidaCapturada, true));
        try {
            sistema.receberLista("ana", lista("LEI-0001", 1));
        } finally {
            System.setOut(saidaOriginal);
        }

        assertEquals("System.out recebeu: " + saidaCapturada, "", saidaCapturada.toString());
        assertEquals("registros de log: " + registros.size(), 0, registros.size());
    }

    /** Exatamente 1 registro, nível >= WARNING, em uma linha e sem o valor rejeitado. */
    private void assertUmaRejeicaoRegistradaSem(String valorRejeitado) {
        assertEquals("quantidade de registros de log", 1, registros.size());
        LogRecord registro = registros.get(0);
        String mensagem = formatador.formatMessage(registro);

        assertTrue("nível abaixo de WARNING: " + registro.getLevel(),
                registro.getLevel().intValue() >= Level.WARNING.intValue());
        assertFalse("mensagem com quebra de linha: " + mensagem,
                mensagem.contains("\n") || mensagem.contains("\r"));
        assertFalse("mensagem contém o valor rejeitado: " + mensagem,
                mensagem.contains(valorRejeitado));
    }
}
