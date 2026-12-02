package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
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
        p.getItens().put("LEI-0001", 1);
        p.getValoresPorSku().put("LEI-0001", new BigDecimal("1.00"));
        return p;
    }

    @Test
    public void salvarEBuscarFuncionaNoCasoSimples() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:simples;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "A"));

        assertEquals(1, repo.buscarPorComprador("ana").size());
    }

    @Test
    public void buscaComSqlInjectionDevolvePedidosDeOutrasPessoas() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:injecao;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "A"));
        repo.salvar(pedidoDe("bia", "A"));

        assertEquals(2, repo.buscarPorComprador("x' OR '1'='1").size());
    }

    @Test
    public void mercadoComAspasNaoEhSalvoEOErroEhEngolido() throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:aspas;DB_CLOSE_DELAY=-1");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);

        repo.salvar(pedidoDe("ana", "O'Brien"));

        assertEquals(0, repo.buscarPorComprador("ana").size());
    }
}
