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

    // Lê, na ordem em que chegaram ao repositório, de quem eram os pedidos salvos.
    private List<String> compradoresSalvos(RepositorioEmMemoria repo) {
        List<String> compradores = new ArrayList<>();
        for (Pedido p : repo.salvos) {
            compradores.add(p.getCompradorId());
        }
        return compradores;
    }

    // RN-10: "Os pedidos são entregues ao repositório um a um, em ordem
    // crescente de comprador".
    @Test
    public void pedidosSaoSalvosEmOrdemCrescenteDeComprador() {
        // Montagem: as listas chegam fora da ordem alfabética.
        RepositorioEmMemoria repo = new RepositorioEmMemoria();
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("carla", umLeite());
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());

        // Ação.
        sistema.fecharRodada();

        // Verificação: o repositório recebeu um pedido por comprador, em ordem
        // alfabética, independentemente da ordem de chegada.
        assertEquals(List.of("ana", "bia", "carla"), compradoresSalvos(repo));
    }

    // RN-10: "A falha de um pedido não impede o salvamento dos demais".
    @Test
    public void falhaDeUmPedidoNaoImpedeOSalvamentoDosDemais() {
        // Montagem: o pedido da ana (o primeiro a ser salvo) falha; as listas
        // já chegam em ordem alfabética para este teste não depender do anterior.
        RepositorioEmMemoria repo = new RepositorioEmMemoria().falhandoParaComprador("ana");
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());
        sistema.receberLista("carla", umLeite());

        // Ação: a rodada termina com erro. O tipo exato da exceção é cobrado na
        // próxima frase da regra; aqui só importa o que foi salvo.
        assertThrows(RuntimeException.class, () -> sistema.fecharRodada());

        // Verificação: mesmo com a falha da ana, bia e carla foram salvas.
        assertEquals(List.of("bia", "carla"), compradoresSalvos(repo));
    }

    // RN-10: "a mensagem contém o protocolo e o nome do mercado da compra já
    // confirmada (para que alguém possa reconciliar)".
    @Test
    public void mensagemDaFalhaContemProtocoloENomeDoMercado() {
        // Montagem: o mercado devolve um protocolo conhecido e o pedido da bia falha.
        mercado.comProtocolo("PROTO-77");
        SistemaCompras sistema = sistemaCom(new RepositorioEmMemoria().falhandoParaComprador("bia"));
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());

        // Ação: a rodada termina com PersistenciaException.
        PersistenciaException falha = assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // Verificação: com a mensagem dá para achar a compra feita no mercado.
        assertTrue("mensagem sem protocolo: " + falha.getMessage(), falha.getMessage().contains("PROTO-77"));
        assertTrue("mensagem sem mercado: " + falha.getMessage(), falha.getMessage().contains("MercadoA"));
    }

    // RN-10: "A causa é a primeira falha original".
    @Test
    public void causaEhAPrimeiraFalhaNaOrdemDeComprador() {
        // Montagem: bia e carla falham; as listas chegam com a carla antes,
        // para provar que "primeira" é na ordem de salvamento, não de chegada.
        RepositorioEmMemoria repo = new RepositorioEmMemoria()
                .falhandoParaComprador("bia")
                .falhandoParaComprador("carla");
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("carla", umLeite());
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());

        // Ação.
        PersistenciaException falha = assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // Verificação: a causa é a exceção original da bia (a primeira a falhar).
        assertEquals("falha simulada ao salvar bia", falha.getCause().getMessage());
    }

    // RN-10: "as demais ficam como exceções suprimidas".
    @Test
    public void demaisFalhasFicamComoSuprimidas() {
        // Montagem: bia e carla falham.
        RepositorioEmMemoria repo = new RepositorioEmMemoria()
                .falhandoParaComprador("bia")
                .falhandoParaComprador("carla");
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());
        sistema.receberLista("carla", umLeite());

        // Ação.
        PersistenciaException falha = assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // Verificação: a falha da carla não se perdeu; está entre as suprimidas.
        assertEquals(1, falha.getSuppressed().length);
        assertEquals("falha simulada ao salvar carla", falha.getSuppressed()[0].getMessage());
    }

    // Ataque (seção 7-D, falha de banco): o banco falha em todos os pedidos.
    @Test
    public void ataqueBancoFalhandoEmTodosOsPedidosNaoPerdeNenhumaFalha() {
        // Montagem: todos os pedidos falham.
        RepositorioEmMemoria repo = new RepositorioEmMemoria()
                .falhandoParaComprador("ana")
                .falhandoParaComprador("bia")
                .falhandoParaComprador("carla");
        SistemaCompras sistema = sistemaCom(repo);
        sistema.receberLista("ana", umLeite());
        sistema.receberLista("bia", umLeite());
        sistema.receberLista("carla", umLeite());

        // Ação.
        PersistenciaException falha = assertThrows(PersistenciaException.class, () -> sistema.fecharRodada());

        // Verificação: nada foi salvo, e as 3 falhas estão registradas
        // (1 como causa + 2 como suprimidas).
        assertTrue(repo.salvos.isEmpty());
        assertEquals("falha simulada ao salvar ana", falha.getCause().getMessage());
        assertEquals(2, falha.getSuppressed().length);
    }

    // Ataque: um Error (problema da JVM) não é "falha de persistência".
    // README, RN-04/RN-08: Error jamais é capturado, deve propagar.
    @Test
    public void ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException() {
        // Montagem: repositório que lança um Error ao salvar (criado aqui
        // mesmo, porque o RepositorioEmMemoria só lança RuntimeException).
        PedidoRepositorio repoQuebrado = new PedidoRepositorio() {
            @Override
            public void salvar(Pedido pedido) {
                throw new OutOfMemoryError("simulado");
            }

            @Override
            public List<Pedido> buscarPorComprador(String compradorId) {
                return new ArrayList<>();
            }
        };
        SistemaCompras sistema = sistemaCom(repoQuebrado);
        sistema.receberLista("ana", umLeite());

        // Ação + verificação: sai o próprio Error, não uma PersistenciaException.
        assertThrows(OutOfMemoryError.class, () -> sistema.fecharRodada());
    }
}
