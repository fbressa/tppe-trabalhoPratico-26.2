package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CaracterizacaoPersistenciaTest {

    private Pedido pedidoDe(String comprador, String mercado) {
        Pedido p = new Pedido();
        p.setId("P-" + comprador);
        p.setCompradorId(comprador);
        p.setMercado(mercado);
        p.setProtocolo("P");
        p.setSubtotal(new BigDecimal("1.00"));
        p.setFrete(new BigDecimal("0.00"));
        p.setTotal(new BigDecimal("1.00"));
        p.setItens(Map.of("LEI-0001", 1));
        p.setValoresPorSku(Map.of("LEI-0001", new BigDecimal("1.00")));
        return p;
    }

    private SistemaCompras sistemaCom(PedidoRepositorio repositorio) {
        MercadoFalso mercado = new MercadoFalso("MercadoA").comPreco("LEI-0001", "1.00");
        List<Mercado> mercados = new ArrayList<>();
        mercados.add(mercado);
        return new SistemaCompras(mercados, repositorio);
    }

    private Map<String, Integer> listaSimples() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        return itens;
    }

    @Test
    public void salvarEBuscarFuncionaNoCasoSimples() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:simples;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "A"));

        assertEquals(1, repo.buscarPorComprador("ana").size());
    }

    @Test
    public void buscaComSqlInjectionNaoDevolvePedidosDeOutrasPessoas() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:injecao;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "A"));
        repo.salvar(pedidoDe("bia", "A"));

        // RN-11: antes a injeção devolvia os 2 pedidos; com a consulta parametrizada, nenhum
        assertEquals(0, repo.buscarPorComprador("x' OR '1'='1").size());
    }

    @Test
    public void mercadoComAspasEhSalvoLiteralmente() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:aspas;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);

        repo.salvar(pedidoDe("ana", "O'Brien"));

        // RN-11: antes o erro de sintaxe era engolido e nada era salvo; agora o nome é gravado como dado
        assertEquals(1, repo.buscarPorComprador("ana").size());
    }

    @Test
    public void listaDePedidosDoResultadoNaoPodeSerAlteradaPorFora() {
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria());
        sistema.receberLista("ana", listaSimples());

        ResultadoRodada resultado = sistema.fecharRodada();

        assertThrows(UnsupportedOperationException.class, () -> resultado.getPedidos().clear());
    }

    @Test
    public void fecharRodadaSemListasLancaIllegalState() {
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria());

        // RN-10: antes devolvia pedidos vazios; agora a rodada sem listas é recusada
        assertThrows(IllegalStateException.class, () -> sistema.fecharRodada());
    }

    @Test
    public void falhaAoSalvarUmPedidoNaoInterrompeOsSeguintes() {
        RepositorioEmMemoria repo = new RepositorioEmMemoria().falhandoParaComprador("ana");
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("ana", listaSimples());
        sistema.receberLista("bia", listaSimples());

        assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // RN-10: antes nada era salvo depois da falha da ana; agora a bia é salva
        assertEquals(1, repo.salvos.size());
    }
}
