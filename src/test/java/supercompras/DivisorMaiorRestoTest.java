package supercompras;

import static org.junit.Assert.*;

import java.util.Map;
import java.util.HashMap;

import org.junit.Test;


public class DivisorMaiorRestoTest {
    @Test
    public void reparteMilCentavosEntrePesosUmDoisQuatro(){
        Map<String, Long> pesosPorComprador = new HashMap<>();

        pesosPorComprador.put("ana", 1L);
        pesosPorComprador.put("bia", 2L);
        pesosPorComprador.put("caio", 4L);


        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(1000L,pesosPorComprador);

        assertEquals(Long.valueOf(143),centavosPorComprador.get("ana"));
        assertEquals(Long.valueOf(286),centavosPorComprador.get("bia"));
        assertEquals(Long.valueOf(571),centavosPorComprador.get("caio"));
        }

    @Test 
    public void empateDosRestosVaiParaOrdemAlfabetica(){
            Map<String, Long> pesosPorComprador = new HashMap<>();

        pesosPorComprador.put("ana", 1L);
        pesosPorComprador.put("bia", 1L);
        pesosPorComprador.put("caio", 1L);

        Map<String, Long> centavosPorComprador = DivisorMaiorResto.repartir(1000L,pesosPorComprador);

        assertEquals(Long.valueOf(334),centavosPorComprador.get("ana"));
        assertEquals(Long.valueOf(333),centavosPorComprador.get("bia"));
        assertEquals(Long.valueOf(333),centavosPorComprador.get("caio"));
        }
    }    

