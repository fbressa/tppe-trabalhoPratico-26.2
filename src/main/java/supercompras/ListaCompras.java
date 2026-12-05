package supercompras;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lista de compras de um comprador (RN-02): SKU -> quantidade.
 * Só existe se o mapa recebido for válido; caso contrário, o construtor falha.
 */
public final class ListaCompras {

    private static final Pattern FORMATO_SKU = Pattern.compile("[A-Z]{3}-[0-9]{4}");
    private static final int MAXIMO_ITENS_LISTA = 20;
    private static final int QUANTIDADE_MINIMA = 1;
    private static final int QUANTIDADE_MAXIMA = 999;

    private final Map<String, Integer> itens;

    public ListaCompras(Map<String, Integer> itens) {
        if (itens == null || itens.isEmpty() || itens.size() > MAXIMO_ITENS_LISTA) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        for (Map.Entry<String, Integer> item : itens.entrySet()) {
            String sku = item.getKey();
            if (sku == null || !FORMATO_SKU.matcher(sku).matches()) {
                throw new EntradaInvalidaException("SKU inválido");
            }
            Integer quantidade = item.getValue();
            if (quantidade == null
                    || quantidade < QUANTIDADE_MINIMA
                    || quantidade > QUANTIDADE_MAXIMA) {
                throw new EntradaInvalidaException("quantidade inválida");
            }
        }
        this.itens = itens;
    }

    public Map<String, Integer> comoMapa() {
        return itens;
    }
}
