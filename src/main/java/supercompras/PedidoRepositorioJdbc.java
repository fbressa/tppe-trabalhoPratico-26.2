package supercompras;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PedidoRepositorioJdbc implements PedidoRepositorio {
    Connection c;

    public PedidoRepositorioJdbc(Connection c) {
        this.c = c;
        // RN-11: textos sem limite de tamanho; nome do mercado e protocolo vêm de fora e
        // precisam voltar idênticos, qualquer que seja o tamanho
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS pedido (id VARCHAR PRIMARY KEY, comprador_id VARCHAR, "
                    + "mercado VARCHAR, protocolo VARCHAR, subtotal DECIMAL(19,2), frete DECIMAL(19,2), total DECIMAL(19,2))");
            s.execute("CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR, sku VARCHAR(20), "
                    + "quantidade INT, valor DECIMAL(19,2))");
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao criar o esquema do banco", e);
        }
    }

    public void salvar(Pedido p) {
        boolean autoCommitOriginal;
        try {
            autoCommitOriginal = c.getAutoCommit();
            c.setAutoCommit(false);
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao iniciar a transação do pedido", e);
        }
        PersistenciaException falha = null;
        try {
            inserirPedido(p);
            inserirItens(p);
            c.commit();
        } catch (SQLException e) {
            desfazer(e);
            falha = new PersistenciaException("falha ao salvar o pedido", e);
        } finally {
            falha = devolverAutoCommit(autoCommitOriginal, falha);
        }
        if (falha != null) {
            throw falha;
        }
    }

    private void inserirPedido(Pedido p) throws SQLException {
        // RN-11: consulta parametrizada; os valores entram nos ? como dados,
        // então aspas, ; e comandos SQL no nome do mercado são gravados literalmente
        try (PreparedStatement s = c.prepareStatement("INSERT INTO pedido VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            s.setString(1, p.getId());
            s.setString(2, p.getCompradorId());
            s.setString(3, p.getMercado());
            s.setString(4, p.getProtocolo());
            s.setBigDecimal(5, p.getSubtotal());
            s.setBigDecimal(6, p.getFrete());
            s.setBigDecimal(7, p.getTotal());
            s.executeUpdate();
        }
    }

    private void inserirItens(Pedido p) throws SQLException {
        // RN-11: preparado uma vez; a cada item só os valores mudam
        try (PreparedStatement si = c.prepareStatement("INSERT INTO pedido_item VALUES (?, ?, ?, ?)")) {
            for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
                si.setString(1, p.getId());
                si.setString(2, e.getKey());
                si.setInt(3, e.getValue());
                si.setBigDecimal(4, p.getValoresPorSku().get(e.getKey()));
                si.executeUpdate();
            }
        }
    }

    private void desfazer(SQLException causa) {
        try {
            c.rollback();
        } catch (SQLException e) {
            causa.addSuppressed(e);
        }
    }

    private PersistenciaException devolverAutoCommit(boolean original, PersistenciaException falha) {
        try {
            c.setAutoCommit(original);
            return falha;
        } catch (SQLException e) {
            if (falha == null) {
                return new PersistenciaException("falha ao devolver o modo de autocommit da conexão", e);
            }
            falha.addSuppressed(e);
            return falha;
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        // RN-11: id fora do formato RN-01 devolve lista vazia, sem nem consultar o banco
        if (!CompradorId.ehValido(compradorId)) {
            return r;
        }
        // RN-11: consulta parametrizada; o id entra como dado (no ?), nunca como parte do SQL
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM pedido WHERE comprador_id = ?")) {
            s.setString(1, compradorId);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    Pedido p = new Pedido();
                    p.setId(rs.getString("id"));
                    p.setCompradorId(rs.getString("comprador_id"));
                    p.setMercado(rs.getString("mercado"));
                    p.setProtocolo(rs.getString("protocolo"));
                    p.setSubtotal(rs.getBigDecimal("subtotal"));
                    p.setFrete(rs.getBigDecimal("frete"));
                    p.setTotal(rs.getBigDecimal("total"));
                    carregarItens(p);
                    r.add(p);
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao buscar os pedidos do comprador", e);
        }
        return r;
    }

    private void carregarItens(Pedido p) throws SQLException {
        Map<String, Integer> itens = new HashMap<>();
        Map<String, BigDecimal> valores = new HashMap<>();
        // RN-11: também parametrizada; o id do pedido veio do banco, mas foi
        // gravado a partir de dados externos (injeção de segunda ordem)
        try (PreparedStatement s = c.prepareStatement("SELECT * FROM pedido_item WHERE pedido_id = ?")) {
            s.setString(1, p.getId());
            try (ResultSet ri = s.executeQuery()) {
                while (ri.next()) {
                    itens.put(ri.getString("sku"), ri.getInt("quantidade"));
                    valores.put(ri.getString("sku"), ri.getBigDecimal("valor"));
                }
            }
        }
        p.setItens(itens);
        p.setValoresPorSku(valores);
    }
}