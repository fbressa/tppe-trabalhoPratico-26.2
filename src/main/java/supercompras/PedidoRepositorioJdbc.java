package supercompras;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.util.HashMap;

public class PedidoRepositorioJdbc implements PedidoRepositorio {
    Connection c;

    public PedidoRepositorioJdbc(Connection c) {
        this.c = c;
        try {
            Statement s = c.createStatement();
            s.execute("CREATE TABLE IF NOT EXISTS pedido (id VARCHAR(200) PRIMARY KEY, comprador_id VARCHAR(100), "
                    + "mercado VARCHAR(200), protocolo VARCHAR(200), subtotal DECIMAL(19,2), frete DECIMAL(19,2), total DECIMAL(19,2))");
            s.execute("CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR(200), sku VARCHAR(20), "
                    + "quantidade INT, valor DECIMAL(19,2))");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void salvar(Pedido p) {
        try {
            // RN-11: consulta parametrizada; os valores entram nos ? como dados,
            // então aspas, ; e comandos SQL no nome do mercado são gravados literalmente
            PreparedStatement s = c.prepareStatement("INSERT INTO pedido VALUES (?, ?, ?, ?, ?, ?, ?)");
            s.setString(1, p.getId());
            s.setString(2, p.getCompradorId());
            s.setString(3, p.getMercado());
            s.setString(4, p.getProtocolo());
            s.setBigDecimal(5, p.getSubtotal());
            s.setBigDecimal(6, p.getFrete());
            s.setBigDecimal(7, p.getTotal());
            s.executeUpdate();
            // RN-11: preparado uma vez; a cada item só os valores mudam
            PreparedStatement si = c.prepareStatement("INSERT INTO pedido_item VALUES (?, ?, ?, ?)");
            for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
                si.setString(1, p.getId());
                si.setString(2, e.getKey());
                si.setInt(3, e.getValue());
                si.setBigDecimal(4, p.getValoresPorSku().get(e.getKey()));
                si.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        // RN-11: id fora do formato RN-01 devolve lista vazia, sem nem consultar o banco
        if (!CompradorId.ehValido(compradorId)) {
            return r;
        }
        try {
            // RN-11: consulta parametrizada; o id entra como dado (no ?), nunca como parte do SQL
            PreparedStatement s = c.prepareStatement("SELECT * FROM pedido WHERE comprador_id = ?");
            s.setString(1, compradorId);
            ResultSet rs = s.executeQuery();
            while (rs.next()) {
                Pedido p = new Pedido();
                p.setId(rs.getString("id"));
                p.setCompradorId(rs.getString("comprador_id"));
                p.setMercado(rs.getString("mercado"));
                p.setProtocolo(rs.getString("protocolo"));
                p.setSubtotal(rs.getBigDecimal("subtotal"));
                p.setFrete(rs.getBigDecimal("frete"));
                p.setTotal(rs.getBigDecimal("total"));
                // RN-11: também parametrizada; o id do pedido veio do banco, mas foi
                // gravado a partir de dados externos (injeção de segunda ordem)
                PreparedStatement s2 = c.prepareStatement("SELECT * FROM pedido_item WHERE pedido_id = ?");
                s2.setString(1, p.getId());
                ResultSet ri = s2.executeQuery();
                while (ri.next()) {
                    Map<String, Integer> itens = new HashMap<>();
                    Map<String, BigDecimal> valores = new HashMap<>();
                    while (ri.next()) {
                        itens.put(ri.getString("sku"), ri.getInt("quantidade"));
                        valores.put(ri.getString("sku"), ri.getBigDecimal("valor"));
                    }
                    p.setItens(itens);
                    p.setValoresPorSku(valores);
                }
                r.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return r;
    }
}
