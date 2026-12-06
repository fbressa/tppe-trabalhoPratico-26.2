package supercompras;

import java.util.regex.Pattern;

/**
 * Identificador de comprador (RN-01): objeto de valor imutável.
 * Só existe se o texto casar inteiro com o formato; caso contrário, o construtor falha.
 */
public final class CompradorId {

    /** RN-01: formato do identificador de comprador (casa o texto inteiro, só ASCII). */
    private static final Pattern FORMATO_ID_COMPRADOR = Pattern.compile("[a-z0-9][a-z0-9_.-]{2,29}");

    private final String valor;

    public CompradorId(String valor) {
        if (!ehValido(valor)) {
            throw new EntradaInvalidaException("identificador de comprador inválido");
        }
        this.valor = valor;
    }

    /** RN-01: diz se o texto está no formato, sem lançar exceção (usado também pela RN-11). */
    public static boolean ehValido(String valor) {
        return valor != null && FORMATO_ID_COMPRADOR.matcher(valor).matches();
    }

    public String valor() {
        return valor;
    }
}
