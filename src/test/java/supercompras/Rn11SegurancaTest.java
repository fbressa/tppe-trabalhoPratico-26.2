package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import org.junit.Test;

/** RN-11: segurança (SQL parametrizado, dados literais) e logs. */
public class Rn11SegurancaTest {

    // Abre um banco H2 em memória com o nome dado. Cada teste usa um nome
    // diferente para não enxergar os dados dos outros (testes independentes).
    private PedidoRepositorioJdbc repositorioNoBanco(String nomeDoBanco) throws Exception {
        Connection conexao = DriverManager.getConnection("jdbc:h2:mem:" + nomeDoBanco + ";DB_CLOSE_DELAY=-1");
        return new PedidoRepositorioJdbc(conexao);
    }

    // Monta um pedido completo e válido do comprador, no mercado informado.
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

    // RN-11: buscarPorComprador "em nenhuma hipótese devolve pedidos de outras
    // pessoas" e "todo acesso ao banco usa consultas parametrizadas".
    @Test
    public void buscaComSqlInjectionNaoDevolvePedidosDeOutrasPessoas() throws Exception {
        // Montagem: o banco tem um pedido da ana e um da bia.
        PedidoRepositorioJdbc repo = repositorioNoBanco("rn11_injecao_busca");
        repo.salvar(pedidoDe("ana", "A"));
        repo.salvar(pedidoDe("bia", "A"));

        // Ação: o "id" é um ataque. Concatenado ao SQL, vira
        // WHERE comprador_id = 'x' OR '1'='1'  -> sempre verdadeiro.
        int encontrados = repo.buscarPorComprador("x' OR '1'='1").size();

        // Verificação: ninguém se chama "x' OR '1'='1", então nada pode voltar.
        assertEquals(0, encontrados);
    }
}
