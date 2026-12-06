package supercompras;

import java.util.Collections;
import java.util.LinkedHashMap;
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
        if (itens == null) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        // Cópia defensiva ANTES de validar: o mapa do chamador é lido uma única vez,
        // e daqui em diante só a cópia é usada (o que foi validado é o que é guardado).
        Map<String, Integer> copia = new LinkedHashMap<>(itens);
        if (copia.isEmpty() || copia.size() > MAXIMO_ITENS_LISTA) {
            throw new EntradaInvalidaException("lista de compras inválida");
        }
        for (Map.Entry<String, Integer> item : copia.entrySet()) {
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
        this.itens = Collections.unmodifiableMap(copia);
    }

    public Map<String, Integer> comoMapa() {
        return itens;
    }
}
