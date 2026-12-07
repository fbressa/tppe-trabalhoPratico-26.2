package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class Rn04CotacaoTest {

    private final List<LogRecord> registros = new ArrayList<>();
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

    @Before
    public void anexaCapturador() {
        Logger.getLogger("").addHandler(capturador);
    }

    @After
    public void removeCapturador() {
        Logger.getLogger("").removeHandler(capturador);
    }

    private static MercadoFalso mercadoValido() {
        return new MercadoFalso("B").comPreco("LEI-0001", "2.00");
    }

    private static String vencedorEntre(Mercado candidato) {
        SistemaCompras sistema = new SistemaCompras(List.of(candidato, mercadoValido()), new RepositorioEmMemoria());
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        return sistema.fecharRodada().getMercadoVencedor();
    }

    @Test
    public void nomeNuloDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso(null).comPreco("LEI-0001", "1.00")));
    }

    @Test
    public void nomeEmBrancoDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("   ").comPreco("LEI-0001", "1.00")));
    }

    @Test
    public void runtimeExceptionAoCotarDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new IllegalStateException("falha"))));
    }

    @Test
    public void mercadoIndisponivelNoFreteDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoNoFrete(new MercadoIndisponivelException("fora do ar"))));
    }

    @Test
    public void errorAoCotarPropaga() {
        assertThrows(LinkageError.class, () -> vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new LinkageError("falha da JVM"))));
    }

    @Test
    public void errorNoFretePropaga() {
        assertThrows(LinkageError.class, () -> vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoNoFrete(new LinkageError("falha da JVM"))));
    }

    @Test
    public void mapaDePrecosNuloDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPrecos(null)));
    }

    @Test
    public void skuAusenteDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A")));
    }

    @Test
    public void precoNuloDesqualifica() {
        Map<String, BigDecimal> precos = new HashMap<>();
        precos.put("LEI-0001", null);
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPrecos(precos)));
    }

    @Test
    public void precoAbaixoDeUmCentavoDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "0.009")));
    }

    @Test
    public void precoDeUmCentavoEhValido() {
        assertEquals("A", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "0.01")));
    }

    @Test
    public void chavesExtrasSaoIgnoradas() {
        Map<String, BigDecimal> precos = new HashMap<>();
        precos.put("LEI-0001", new BigDecimal("1.00"));
        precos.put("XXX-9999", null);
        precos.put(null, new BigDecimal("-5"));
        assertEquals("A", vencedorEntre(new MercadoFalso("A").comPrecos(precos)));
    }

    @Test
    public void freteNuloDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete(null)));
    }

    @Test
    public void freteNegativoDesqualifica() {
        assertEquals("B", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("-0.01")));
    }

    @Test
    public void freteZeroEhValido() {
        assertEquals("A", vencedorEntre(new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("0")));
    }

    @Test
    public void precosSaoCopiadosNoInstanteDaCotacao() {
        Map<String, BigDecimal> precos = new HashMap<>();
        precos.put("LEI-0001", new BigDecimal("1.00"));
        MercadoFalso traidor = new MercadoFalso("A") {
            @Override
            public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
                precos.put("LEI-0001", new BigDecimal("100.00"));
                return super.frete(itens);
            }
        }.comPrecos(precos);
        SistemaCompras sistema = new SistemaCompras(List.of(traidor), new RepositorioEmMemoria());
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        sistema.receberLista("ana", itens);

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(new BigDecimal("1.00"), resultado.getTotalLote());
        assertEquals(new BigDecimal("1.00"), traidor.precosRecebidosNaCompra.get("LEI-0001"));
    }

    @Test
    public void desqualificacaoEhRegistradaEmUmaLinha() {
        vencedorEntre(new MercadoFalso("A\nINJETADO").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new IllegalStateException("falha")));

        assertTrue(registros.stream().anyMatch(r -> r.getLevel().intValue() >= Level.WARNING.intValue()));
        for (LogRecord registro : registros) {
            assertFalse(registro.getMessage().contains("\n"));
            assertFalse(registro.getMessage().contains("INJETADO"));
        }
    }
}
