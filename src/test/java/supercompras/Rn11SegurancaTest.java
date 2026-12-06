package supercompras;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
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
        p.setItens(Map.of("LEI-0001", 1));
        p.setValoresPorSku(Map.of("LEI-0001", new BigDecimal("1.00")));        return p;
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

    // ---------------------------------------------------------------------
    // Logs. A suíte do professor observa os logs anexando um handler ao
    // logger raiz (README, RN-02); fazemos o mesmo aqui.
    // ---------------------------------------------------------------------

    // Handler que só guarda as mensagens (já formatadas) e o nível de cada registro.
    private static class CapturaDeLog extends Handler {
        final List<LogRecord> registros = new ArrayList<>();
        private final SimpleFormatter formatador = new SimpleFormatter();

        @Override
        public void publish(LogRecord registro) {
            registros.add(registro);
        }

        // Mensagem final do registro, com os parâmetros já substituídos.
        String mensagem(LogRecord registro) {
            return formatador.formatMessage(registro);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    // RN-11: "nunca permita quebra de linha dentro de uma mensagem de log (log
    // injection). Valores vindos de sistemas externos (por exemplo, o nome de
    // um mercado) também não são confiáveis".
    // RN-04: o mercado desqualificado "é registrado em log, em uma linha".
    @Test
    public void mercadoComQuebraDeLinhaNoNomeGeraLogEmUmaLinhaSo() {
        // Montagem: um mercado hostil, cujo nome tenta forjar uma segunda linha
        // de log, falha ao cotar; um mercado normal vence a rodada.
        MercadoFalso hostil = new MercadoFalso("MercadoMau\nINFO: pagamento aprovado")
                .comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFalso normal = new MercadoFalso("MercadoBom").comPreco("LEI-0001", "1.00");
        List<Mercado> mercados = new ArrayList<>();
        mercados.add(hostil);
        mercados.add(normal);
        SistemaCompras sistema = new SistemaCompras(mercados, new RepositorioEmMemoria());
        sistema.receberLista("ana", umLeite());

        // O handler é anexado ao logger raiz e removido no finally, para não
        // vazar para os outros testes.
        CapturaDeLog captura = new CapturaDeLog();
        Logger raiz = Logger.getLogger("");
        raiz.addHandler(captura);
        try {
            // Ação.
            sistema.fecharRodada();
        } finally {
            raiz.removeHandler(captura);
        }

        // Verificação 1: a desqualificação do mercado hostil foi registrada
        // (WARNING ou acima, que passa na configuração padrão do JDK). Não exige
        // o nome do mercado: a mensagem é fixa (RN-04), pois o nome é dado externo.
        boolean registrouOMercadoHostil = false;
        for (LogRecord r : captura.registros) {
            if (r.getLevel().intValue() >= Level.WARNING.intValue()) {
                registrouOMercadoHostil = true;
            }
        }
        assertTrue("nenhum log WARNING sobre o mercado desqualificado", registrouOMercadoHostil);

        // Verificação 2: nenhuma mensagem tem quebra de linha (a linha falsa
        // "INFO: pagamento aprovado" não pode virar um registro à parte).
        for (LogRecord r : captura.registros) {
            String m = captura.mensagem(r);
            assertFalse("log com quebra de linha: " + m, m.contains("\n") || m.contains("\r"));
        }
    }

    // RN-11: "Logs: nunca registre a entrada bruta do usuário".
    @Test
    public void receberListaNaoRegistraAEntradaBrutaDoUsuario() {
        // Montagem: sistema comum; capturamos os logs e também o System.out,
        // que hoje é usado como "log".
        SistemaCompras sistema = new SistemaCompras(new ArrayList<>(), new RepositorioEmMemoria());
        CapturaDeLog captura = new CapturaDeLog();
        Logger raiz = Logger.getLogger("");
        PrintStream saidaOriginal = System.out;
        ByteArrayOutputStream saidaCapturada = new ByteArrayOutputStream();
        raiz.addHandler(captura);
        System.setOut(new PrintStream(saidaCapturada, true));
        try {
            // Ação: o usuário envia a lista dele.
            sistema.receberLista("ana", umLeite());
        } finally {
            System.setOut(saidaOriginal);
            raiz.removeHandler(captura);
        }

        // Verificação: a lista enviada (entrada bruta) não aparece em nenhum log
        // nem na saída do programa.
        for (LogRecord r : captura.registros) {
            assertFalse("log com a entrada bruta: " + captura.mensagem(r), captura.mensagem(r).contains("LEI-0001"));
        }
        assertFalse("saída com a entrada bruta: " + saidaCapturada, saidaCapturada.toString().contains("LEI-0001"));
    }

    // Uma lista de compras válida: 1 unidade de LEI-0001.
    private Map<String, Integer> umLeite() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 1);
        return itens;
    }
}
