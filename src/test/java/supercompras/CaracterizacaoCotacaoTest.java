package supercompras;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Ignore;
import org.junit.Test;

public class CaracterizacaoCotacaoTest {

    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new HashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }

    @Test
    public void loteSomaAsQuantidadesDosCompradores() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("bia", lista("LEI-0001", 3));
        sistema.fecharRodada();

        assertEquals(Integer.valueOf(5), mercado.loteRecebido.get("LEI-0001"));
    }

    @Ignore("comportamento do legado substituído pela RN-03: o lote agora é imutável (ver Rn03LoteTest.loteEntregueAoMercadoEhImutavel)")
    @Test
    public void loteEntregueAoMercadoPodeSerAlterado() {
        MercadoFalso mercado = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();
        mercado.loteRecebido.put("XXX-0000", 1);

        assertEquals(Integer.valueOf(1), mercado.loteRecebido.get("XXX-0000"));
    }

    @Ignore("comportamento do legado substituído pela RN-05: o frete agora entra no total (ver Rn05TotalMercadoTest.freteEntraNaEscolhaDoMercado)")
    @Test
    public void escolhaDoMercadoIgnoraOFrete() {
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00").comFrete("100.00");
        MercadoFalso b = new MercadoFalso("B").comPreco("LEI-0001", "1.10").comFrete("0");
        SistemaCompras sistema = new SistemaCompras(List.of(b, a), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("A", sistema.fecharRodada().getMercadoVencedor());
    }

    @Ignore("comportamento do legado substituído pela RN-04: mercado sem o item é desqualificado (ver Rn04CotacaoTest.skuAusenteDesqualifica)")
    @Test
    public void mercadoSemOItemVenceEOSistemaQuebra() {
        MercadoFalso semItem = new MercadoFalso("A");
        MercadoFalso comItem = new MercadoFalso("B").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(comItem, semItem), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        try {
            sistema.fecharRodada();
            fail("deveria lançar NullPointerException");
        } catch (NullPointerException esperado) {
        }
    }

    @Test
    public void mercadoIndisponivelAoCotarEhIgnorado() {
        MercadoFalso foraDoAr = new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFalso disponivel = new MercadoFalso("B").comPreco("LEI-0001", "2.00");
        SistemaCompras sistema = new SistemaCompras(List.of(foraDoAr, disponivel), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("B", sistema.fecharRodada().getMercadoVencedor());
    }

    @Ignore("comportamento do legado substituído pela RN-04: Error propaga (ver Rn04CotacaoTest.errorAoCotarPropaga)")
    @Test
    public void errorAoCotarTambemEhEngolido() {
        MercadoFalso comErro = new MercadoFalso("A").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new AssertionError("erro da JVM"));
        MercadoFalso normal = new MercadoFalso("B").comPreco("LEI-0001", "2.00");
        SistemaCompras sistema = new SistemaCompras(List.of(comErro, normal), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("B", sistema.fecharRodada().getMercadoVencedor());
    }

    @Ignore("comportamento do legado substituído pela RN-06: no empate vence o menor nome() (ver Rn06DesempateTest.noEmpateVenceOMenorNomeMesmoSendoOUltimoDaLista)")
    @Test
    public void noEmpateVenceOPrimeiroDaLista() {
        MercadoFalso z = new MercadoFalso("Z").comPreco("LEI-0001", "1.00");
        MercadoFalso a = new MercadoFalso("A").comPreco("LEI-0001", "1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(z, a), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Z", sistema.fecharRodada().getMercadoVencedor());
    }
}
