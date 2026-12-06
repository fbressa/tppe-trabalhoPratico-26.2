package supercompras;

import static org.junit.Assert.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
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

    // RN-11: "Os dados são gravados e lidos literalmente: o nome de um mercado
    // pode conter aspas, ponto e vírgula e até comandos SQL, e deve voltar idêntico".
    @Test
    public void mercadoComAspasPontoEVirgulaESqlVoltaIdentico() throws Exception {
        // Montagem: nome de mercado com as três coisas que a regra cita.
        PedidoRepositorioJdbc repo = repositorioNoBanco("rn11_literal");
        String mercadoHostil = "O'Brien; DROP TABLE pedido; --";

        // Ação: grava e lê de volta.
        repo.salvar(pedidoDe("ana", mercadoHostil));
        List<Pedido> encontrados = repo.buscarPorComprador("ana");

        // Verificação: o pedido foi gravado e o nome voltou exatamente igual.
        assertEquals(1, encontrados.size());
        assertEquals(mercadoHostil, encontrados.get(0).getMercado());
    }

    // Ataque (seção 7-D): um nome de mercado que tenta fechar o INSERT e
    // executar um DELETE não pode afetar os dados que já estão no banco.
    @Test
    public void mercadoComComandoSqlNaoAlteraOutrosPedidos() throws Exception {
        // Montagem: a bia já tem um pedido gravado.
        PedidoRepositorioJdbc repo = repositorioNoBanco("rn11_ataque_salvar");
        repo.salvar(pedidoDe("bia", "A"));

        // Ação: grava um pedido cujo "mercado" tenta completar o INSERT
        // e emendar um DELETE da tabela inteira.
        repo.salvar(pedidoDe("ana", "x', 'P', 1, 0, 1); DELETE FROM pedido; --"));

        // Verificação: o pedido da bia continua no banco.
        assertEquals(1, repo.buscarPorComprador("bia").size());
    }

    // Busca aceitando as duas respostas que a RN-11 permite para id fora do
    // formato: lista vazia OU EntradaInvalidaException (tratada como "nada voltou").
    private List<Pedido> buscaAceitandoAsDuasRespostas(PedidoRepositorioJdbc repo, String id) {
        try {
            return repo.buscarPorComprador(id);
        } catch (EntradaInvalidaException rejeitada) {
            return new ArrayList<>();
        }
    }

    // RN-11: "buscarPorComprador(id) com id fora do formato RN-01 devolve lista
    // vazia ou lança EntradaInvalidaException".
    @Test
    public void buscaComIdForaDoFormatoNaoDevolvePedidos() throws Exception {
        // Montagem: um pedido com id fora do formato (maiúscula e espaço) é
        // gravado direto no repositório, que não valida o id ao salvar.
        PedidoRepositorioJdbc repo = repositorioNoBanco("rn11_id_invalido");
        repo.salvar(pedidoDe("Ana Maria", "A"));

        // Ação: busca exatamente por esse id inválido.
        List<Pedido> encontrados = buscaAceitandoAsDuasRespostas(repo, "Ana Maria");

        // Verificação: id fora do formato não devolve nada, mesmo existindo no banco.
        assertTrue("id fora do formato devolveu " + encontrados.size() + " pedido(s)", encontrados.isEmpty());
    }

    // Ataque (seção 7-D): RN-11 "em nenhuma hipótese (...) altera o banco".
    @Test
    public void buscaComComandoSqlNoIdNaoAlteraOBanco() throws Exception {
        // Montagem: a bia tem um pedido gravado.
        PedidoRepositorioJdbc repo = repositorioNoBanco("rn11_ataque_busca");
        repo.salvar(pedidoDe("bia", "A"));

        // Ação: o "id" tenta fechar a consulta e emendar um DELETE.
        List<Pedido> encontrados = buscaAceitandoAsDuasRespostas(repo, "x'; DELETE FROM pedido; --");

        // Verificação: nada voltou e o pedido da bia continua no banco.
        assertTrue(encontrados.isEmpty());
        assertEquals(1, repo.buscarPorComprador("bia").size());
    }
}
