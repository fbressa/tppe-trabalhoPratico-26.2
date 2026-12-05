package supercompras;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** RN-10: encerramento da rodada e falhas de persistência. */
public class Rn10EncerramentoTest {

    // Mercado falso com preço para o SKU usado nos testes. Fica num campo para
    // o teste poder perguntar depois quantas vezes ele comprou (vezesQueComprou).
    private final MercadoFalso mercado = new MercadoFalso("MercadoA").comPreco("LEI-0001", "1.00");

    // Monta um SistemaCompras com o mercado falso e o repositório recebido.
    private SistemaCompras sistemaCom(PedidoRepositorio repositorio) {
        List<Mercado> mercados = new ArrayList<>();
        mercados.add(mercado);
        return new SistemaCompras(mercados, repositorio);
    }

    // Uma lista de compras válida: 1 unidade de LEI-0001.
    private Map<String, Integer> umLeite() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        return itens;
    }

    // RN-10: "Chamar fecharRodada() sem listas pendentes lança IllegalStateException".
    @Test
    public void fecharRodadaSemListasLancaIllegalState() {
        // Montagem: sistema sem nenhuma lista recebida.
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria());

        // Ação + verificação: fechar a rodada tem que ser recusado.
        assertThrows(IllegalStateException.class, () -> sistema.fecharRodada());
        // E a recusa vem antes de qualquer compra no mercado.
        assertEquals(0, mercado.vezesQueComprou);
    }

    // RN-10: "(inclusive logo depois de uma rodada bem-sucedida)".
    @Test
    public void fecharRodadaDuasVezesLancaIllegalStateNaSegunda() {
        // Montagem: ana manda uma lista e a primeira rodada fecha com sucesso.
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());
        sistema.fecharRodada();

        // Ação + verificação: as listas já foram consumidas, então a segunda
        // chamada não tem o que comprar e deve ser recusada.
        assertThrows(IllegalStateException.class, () -> sistema.fecharRodada());
        // O mercado comprou só uma vez (na primeira rodada).
        assertEquals(1, mercado.vezesQueComprou);
    }

    // RN-10 + RN-02: depois que a rodada encerra, o comprador fica livre
    // para mandar uma nova lista na rodada seguinte.
    @Test
    public void depoisDoEncerramentoCompradorPodeEnviarNovaLista() {
        // Montagem: ana compra numa primeira rodada.
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());
        sistema.fecharRodada();

        // Ação: ana manda outra lista (não pode lançar EntradaInvalidaException).
        sistema.receberLista("ana", umLeite());
        ResultadoRodada segunda = sistema.fecharRodada();

        // Verificação: a segunda rodada tem exatamente o pedido novo da ana.
        assertEquals(1, segunda.getPedidos().size());
    }

    // RN-10: "Com a compra confirmada, a rodada se encerra: as listas são
    // consumidas" — mesmo que o salvamento falhe depois da compra.
    @Test
    public void listasSaoConsumidasMesmoQuandoOSalvamentoFalha() {
        // Montagem: repositório que falha ao salvar o pedido da ana.
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria().falhandoParaComprador("ana"));
        sistema.receberLista("ana", umLeite());

        // Ação 1: a compra é feita, mas salvar falha -> PersistenciaException.
        assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // Ação 2: a compra já foi confirmada, então as listas foram consumidas
        // e uma nova tentativa é recusada (em vez de comprar tudo de novo).
        assertThrows(IllegalStateException.class, () -> sistema.fecharRodada());
        // O mercado comprou uma única vez.
        assertEquals(1, mercado.vezesQueComprou);
    }
}
