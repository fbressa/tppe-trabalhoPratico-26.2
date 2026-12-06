package supercompras;

import static org.junit.Assert.*;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class Rn12PersistenciaJdbcTest {


    private Connection novaConexao(String nome) throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:rn12_" + nome + ";DB_CLOSE_DELAY=-1");
    }

    private Pedido pedidoDe(String comprador, String sku) {
        Pedido p = new Pedido();
        p.setId("P-" + comprador);
        p.setCompradorId(comprador);
        p.setMercado("A");
        p.setProtocolo("P");
        p.setSubtotal(new BigDecimal("1.00"));
        p.setFrete(new BigDecimal("0.00"));
        p.setTotal(new BigDecimal("1.00"));
        p.setItens(Map.of(sku, 1));
        p.setValoresPorSku(Map.of(sku, new BigDecimal("1.00")));
        return p;
    }

    private void executar(Connection conexao, String sql) throws SQLException {
        try (Statement s = conexao.createStatement()) {
            s.execute(sql);
        }
    }

    private int contarPedidos(Connection conexao) throws SQLException {
        try (Statement s = conexao.createStatement();
                ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM pedido")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static class ConexaoEspia {
        final AtomicInteger abertos = new AtomicInteger();
        final AtomicBoolean fechada = new AtomicBoolean(false);
        final Connection conexao;

        ConexaoEspia(Connection real) {
            this.conexao = (Connection) Proxy.newProxyInstance(
                    Espia.class.getClassLoader(),
                    new Class<?>[] { Connection.class },
                    new Espia(real, abertos, fechada, true));
        }
    }

    private static class Espia implements InvocationHandler {
        private final Object alvo;
        private final AtomicInteger abertos;
        private final AtomicBoolean conexaoFechada;
        private final boolean ehConexao;
        private boolean fechado = false;

        Espia(Object alvo, AtomicInteger abertos, AtomicBoolean conexaoFechada, boolean ehConexao) {
            this.alvo = alvo;
            this.abertos = abertos;
            this.conexaoFechada = conexaoFechada;
            this.ehConexao = ehConexao;
        }

        @Override
        public Object invoke(Object proxy, Method metodo, Object[] args) throws Throwable {
            if (metodo.getName().equals("close")) {
                if (ehConexao) {
                    conexaoFechada.set(true);
                } else if (!fechado) {
                    fechado = true;
                    abertos.decrementAndGet();
                }
            }
            Object resultado;
            try {
                resultado = metodo.invoke(alvo, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            return embrulhar(resultado);
        }

        private Object embrulhar(Object r) {
            if (r instanceof PreparedStatement) {
                return novo(r, PreparedStatement.class);
            }
            if (r instanceof Statement) {
                return novo(r, Statement.class);
            }
            if (r instanceof ResultSet) {
                return novo(r, ResultSet.class);
            }
            return r;
        }

        private Object novo(Object r, Class<?> tipo) {
            abertos.incrementAndGet();
            return Proxy.newProxyInstance(
                    Espia.class.getClassLoader(),
                    new Class<?>[] { tipo },
                    new Espia(r, abertos, conexaoFechada, false));
        }
    }


    @Test
    public void construtorCriaOEsquemaSeNaoExistir() throws Exception {
        Connection conexao = novaConexao("esquema");

        new PedidoRepositorioJdbc(conexao);
        new PedidoRepositorioJdbc(conexao); 

        assertEquals(0, contarPedidos(conexao));
    }

    @Test
    public void construtorComFalhaDeBancoLancaPersistenciaException() throws Exception {
        Connection conexao = novaConexao("construtor_falha");
        conexao.close();

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> new PedidoRepositorioJdbc(conexao));

        assertTrue(falha.getCause() instanceof SQLException);
    }

    @Test
    public void repositorioNuncaFechaAConexao() throws Exception {
        Connection real = novaConexao("nao_fecha");
        ConexaoEspia espia = new ConexaoEspia(real);
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(espia.conexao);

        repo.salvar(pedidoDe("ana", "LEI-0001"));
        repo.buscarPorComprador("ana");
        assertThrows(PersistenciaException.class, () -> repo.salvar(pedidoDe("ana", "LEI-0001"))); // id repetido

        assertFalse(espia.fechada.get());
        assertFalse(real.isClosed());
    }

    @Test
    public void salvarDevolveOAutocommitLigadoQuandoAchouLigado() throws Exception {
        Connection conexao = novaConexao("auto_ligado");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        assertTrue(conexao.getAutoCommit());

        repo.salvar(pedidoDe("ana", "LEI-0001"));

        assertTrue(conexao.getAutoCommit());
        assertEquals(1, repo.buscarPorComprador("ana").size());
    }

    @Test
    public void salvarDevolveOAutocommitDesligadoQuandoAchouDesligado() throws Exception {
        Connection conexao = novaConexao("auto_desligado");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        conexao.setAutoCommit(false);

        repo.salvar(pedidoDe("ana", "LEI-0001"));

        assertFalse(conexao.getAutoCommit());
        assertEquals(1, repo.buscarPorComprador("ana").size());
    }

    @Test
    public void falhaNoSalvarViraPersistenciaExceptionComCausaSql() throws Exception {
        Connection conexao = novaConexao("falha_causa");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "LEI-0001"));

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> repo.salvar(pedidoDe("ana", "LEI-0001")));

        assertTrue(falha.getCause() instanceof SQLException);
    }

    @Test
    public void falhaNoSalvarDevolveOAutocommitAoModoOriginal() throws Exception {
        Connection conexao = novaConexao("falha_autocommit");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        repo.salvar(pedidoDe("ana", "LEI-0001"));

        assertThrows(PersistenciaException.class, () -> repo.salvar(pedidoDe("ana", "LEI-0001")));

        assertTrue(conexao.getAutoCommit());
    }

    @Test
    public void falhaNoItemDesfazOPedidoInteiro() throws Exception {
        Connection conexao = novaConexao("atomico");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        String skuQueNaoCabeNaColuna = "SKU-QUE-NAO-CABE-NA-COLUNA-DE-VINTE";

        assertThrows(PersistenciaException.class,
                () -> repo.salvar(pedidoDe("ana", skuQueNaoCabeNaColuna)));

        assertEquals(0, contarPedidos(conexao));
    }

    @Test
    public void bancoSemATabelaDeItensNaoDeixaPedidoPelaMetade() throws Exception {
        Connection conexao = novaConexao("ataque_tabela");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        executar(conexao, "DROP TABLE pedido_item");

        assertThrows(PersistenciaException.class, () -> repo.salvar(pedidoDe("ana", "LEI-0001")));

        assertEquals(0, contarPedidos(conexao));
        assertTrue(conexao.getAutoCommit());
    }

    @Test
    public void salvarComConexaoFechadaLancaPersistenciaException() throws Exception {
        Connection conexao = novaConexao("salvar_fechada");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        conexao.close();

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> repo.salvar(pedidoDe("ana", "LEI-0001")));

        assertTrue(falha.getCause() instanceof SQLException);
    }

    @Test
    public void buscarComConexaoFechadaLancaPersistenciaException() throws Exception {
        Connection conexao = novaConexao("buscar_fechada");
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(conexao);
        conexao.close();

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> repo.buscarPorComprador("ana"));

        assertTrue(falha.getCause() instanceof SQLException);
    }

    @Test
    public void recursosJdbcSaoFechadosNoCaminhoFeliz() throws Exception {
        ConexaoEspia espia = new ConexaoEspia(novaConexao("recursos_feliz"));
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(espia.conexao);

        repo.salvar(pedidoDe("ana", "LEI-0001"));
        assertEquals(1, repo.buscarPorComprador("ana").size());

        assertEquals(0, espia.abertos.get());
    }

    @Test
    public void recursosJdbcSaoFechadosQuandoOSalvarFalha() throws Exception {
        ConexaoEspia espia = new ConexaoEspia(novaConexao("recursos_salvar"));
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(espia.conexao);
        repo.salvar(pedidoDe("ana", "LEI-0001"));

        try {
            repo.salvar(pedidoDe("ana", "LEI-0001")); 
        } catch (RuntimeException esperada) {
            
        }

        assertEquals(0, espia.abertos.get());
    }

    @Test
    public void recursosJdbcSaoFechadosQuandoABuscaFalhaNoMeio() throws Exception {
        Connection real = novaConexao("recursos_busca");
        ConexaoEspia espia = new ConexaoEspia(real);
        PedidoRepositorioJdbc repo = new PedidoRepositorioJdbc(espia.conexao);
        executar(real, "INSERT INTO pedido VALUES ('P-ana', 'ana', 'A', 'P', 1.00, 0.00, 1.00)");
        executar(real, "DROP TABLE pedido_item");

        assertThrows(PersistenciaException.class, () -> repo.buscarPorComprador("ana"));

        assertEquals(0, espia.abertos.get());
    }
}