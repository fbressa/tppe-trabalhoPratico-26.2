package supercompras;

import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;

public class DivisorMaiorResto {
    public static Map<String, Long> repartir(long total, Map<String,Long> pesos){
        long somaDosPesos = 0;
        for(long peso : pesos.values()){
            somaDosPesos = somaDosPesos + peso; 
        }

        Map<String, Long> centavos = new HashMap<>();
        if (somaDosPesos == 0) {
            for (String comprador : pesos.keySet()) {
                centavos.put(comprador, 0L);
            }
            return centavos;
        }
        Map<String, Long> restos = new HashMap<>();
        long somaDosQuocientes = 0; 
        for(String comprador : pesos.keySet()){
            long peso = pesos.get(comprador);
            long produto = total * peso;
            long quociente = produto / somaDosPesos;
            long resto = produto % somaDosPesos;

            centavos.put(comprador, quociente);
            restos.put(comprador, resto);
            somaDosQuocientes = somaDosQuocientes + quociente;
        }

        long centavosRestantes = (total - somaDosQuocientes); 
        List<String> filaDoResto = new ArrayList<>(pesos.keySet());
        filaDoResto.sort((a, b) -> {
            int comparacaoDosRestos = Long.compare(restos.get(b), restos.get(a));
            if (comparacaoDosRestos != 0) {
                return comparacaoDosRestos;
            }
            return a.compareTo(b);
        });
        for (int i = 0; i < centavosRestantes; i++){
            String comprador = filaDoResto.get(i);
            centavos.put(comprador,centavos.get(comprador) + 1);
        }
        return centavos;
    }
}
