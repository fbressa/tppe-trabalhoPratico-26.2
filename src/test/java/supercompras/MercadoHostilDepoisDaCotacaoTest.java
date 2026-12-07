package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Ataques de mercado hostil depois da cotação (RN-04, RN-09, RN-11):
 * o que foi validado na cotação é o que vale até o fim da rodada, e
 * dados externos longos são gravados e lidos literalmente.
 */
public class MercadoHostilDepoisDaCotacaoTest {

    /** Mercado que responde nome() uma vez e depois passa a lançar exceção. */
    private static class MercadoQueMudaDeNome extends MercadoFalso {
        private int chamadasAoNome = 0;

        MercadoQueMudaDeNome(String nome) {
            super(nome);
        }

        @Override
        public String nome() {
            chamadasAoNome++;
            if (chamadasAoNome > 1) {
                throw new IllegalStateException("nome indisponível");
            }
            return super.nome();
        }
    }

    // RN-04/RN-09: o nome do vencedor é o validado na cotação; chamar nome()
    // de novo depois da compra deixaria o mercado derrubar a rodada já paga.
    @Test
    public void nomeDoVencedorEhOValidadoNaCotacaoMesmoQueNomeFalheDepois() {
        MercadoFalso mercado = new MercadoQueMudaDeNome("Barato").comPreco("LEI-0001", "2.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals("Barato", r.getMercadoVencedor());
        assertEquals("Barato", r.getPedidos().get(0).getMercado());
    }

    // RN-11: dados externos (nome do mercado, protocolo) são gravados e lidos
    // literalmente, qualquer que seja o tamanho.
    @Test
    public void nomeDeMercadoEProtocoloLongosVoltamIdenticosDoBanco() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:hostil_textos_longos;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        String mercadoLongo = "M'; DROP TABLE pedido; --" + "x".repeat(500);
        String protocoloLongo = "P".repeat(500);
        Pedido p = new Pedido();
        p.setId(protocoloLongo + "-ana");
        p.setCompradorId("ana");
        p.setMercado(mercadoLongo);
        p.setProtocolo(protocoloLongo);
        p.setSubtotal(new BigDecimal("1.00"));
        p.setFrete(new BigDecimal("0.00"));
        p.setTotal(new BigDecimal("1.00"));
        p.setItens(Map.of("LEI-0001", 1));
        p.setValoresPorSku(Map.of("LEI-0001", new BigDecimal("1.00")));

        repo.salvar(p);
        List<Pedido> encontrados = repo.buscarPorComprador("ana");

        assertEquals(1, encontrados.size());
        assertEquals(mercadoLongo, encontrados.get(0).getMercado());
        assertEquals(protocoloLongo, encontrados.get(0).getProtocolo());
        assertEquals(protocoloLongo + "-ana", encontrados.get(0).getId());
    }
}
