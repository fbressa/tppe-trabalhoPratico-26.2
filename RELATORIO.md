# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | Campos públicos | SistemaCompras.java, campos mercados, repo e listas (linhas 11–13) | | | |
| 2 | obsessão por primitivos | SistemaCompras.java, linha 22, assinatura receberLista(String compradorId, Map<String, Integer> itens); linha 13, campo Map<String, Map<String, Integer>> listas; linha 27, listas.put(compradorId, itens) | Replace Primitive with Object (`CompradorId`, `ListaCompras`) na entrada de receberLista; o campo listas mantém o tipo original para não interferir no fecharRodada e na RN-07 | ContratoApiTest, CaracterizacaoEntradaTest, Rn01IdentificadorCompradorTest, Rn02ListaDeComprasTest, CaracterizacaoCompraTest | `5b6f92b` (CompradorId), `69ca7c9` (ListaCompras) |
| 3 | Exposição de estruturas internas | SistemaCompras.java, receberLista, linha 27: `listas.put(compradorId, itens)` (guarda o mesmo mapa recebido, sem cópia) | Cópia defensiva em `ListaCompras`: o mapa recebido é copiado antes da validação e guardado como `Collections.unmodifiableMap` | alterarMapaDepoisDeEnviarNaoAfetaOLote (a caracterização guardaOMesmoMapaRecebidoSemCopia ficou com `@Ignore`) | `f2830f0` (test), `52e24a3` (fix) |
| 4 | Null como sinal | SistemaCompras.java, receberLista, linhas 24 a 26: `if (itens == null) { return; }` | | listaNulaEhIgnoradaSemErro | |

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | `Rn01IdentificadorCompradorTest` (presença, tamanho de 3 a 30, caracteres permitidos e ataques `ana\n`, dígitos árabes e cirílico) e a caracterização atualizada `rejeitaIdentificadorInvalido`, em `CaracterizacaoEntradaTest`. Limites aceitos em `e0253b4`; ataques em `63521f5` | `d01d155` (nulo/vazio), `b1eb706` (> 30), `197085e` (< 3), `77fe19b` (caracteres) | `ef31285`, `35af9fa`, `4f6a21c`, `d16441c` | Simplify Conditional Expression (`5557072`); Replace Magic Number with Symbolic Constant (`90a9e47`); Replace Magic Literal na regex do id, removendo as constantes de tamanho que ficaram sem uso (`90033c0`) |
| RN-02 | | | | |
| RN-03 | | | | |
| RN-04 | | | | |
| RN-05 | | | | |
| RN-06 | | | | |
| RN-07 | `DivisorMaiorRestoTest`: `reparteMilCentavosEntrePesosUmDoisQuatro`, `empateDosRestosVaiParaOrdemAlfabetica`, `reparteQuandoSomaDosPesosEhZero`, `valorPorSkuEhRepartidoProporcionalmenteAQuantidadePedida`, `freteEhRepartidoProporcionalmenteAoSubtotal` | 430a906, f188029, a759ea7
0554c7e, 8907875 | af6eeca, f2fd1eb, 3441d72, 27e6092 | 7b273f7, cdd53ee |
| RN-08 | | | | |
| RN-09 | | | | |
| RN-10 | `Rn10EncerramentoTest`: `fecharRodadaSemListasLancaIllegalState`, `fecharRodadaDuasVezesLancaIllegalStateNaSegunda`, `depoisDoEncerramentoCompradorPodeEnviarNovaLista` (proteção), `listasSaoConsumidasMesmoQuandoOSalvamentoFalha`, `pedidosSaoSalvosEmOrdemCrescenteDeComprador`, `falhaDeUmPedidoNaoImpedeOSalvamentoDosDemais`, `mensagemDaFalhaContemProtocoloENomeDoMercado`, `causaEhAPrimeiraFalhaNaOrdemDeComprador` (proteção), `demaisFalhasFicamComoSuprimidas` e os ataques `ataqueBancoFalhandoEmTodosOsPedidosNaoPerdeNenhumaFalha` e `ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException`; caracterizações atualizadas `fecharRodadaSemListasLancaIllegalState` e `falhaAoSalvarUmPedidoNaoInterrompeOsSeguintes`, em `CaracterizacaoPersistenciaTest` | `b5b6b2f` (encerramento), `486b196` (ordem e falha isolada), `1362658` (mensagem, causa, suprimidas e ataques) | `ea6cbf3` (IllegalStateException e TreeMap), `0283c24` (clear após a compra e salvamento tolerante a falhas), `32c1a05` (mensagem com protocolo e mercado e falhas suprimidas) | |
| RN-11 | | | | |
| RN-12 | | | | |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | `SistemaCompras.receberLista`, validação do identificador com `FORMATO_ID_COMPRADOR` e `matches()` | Identificador malicioso ou fora do formato entrando no sistema | `Rn01IdentificadorCompradorTest`, ataques `ana\n`, dígitos árabes e cirílico (`63521f5`) | Uma verificação de regex por chamada; mensagem genérica, que não diz qual parte do id está errada |
| Fail fast / pré-condição | `SistemaCompras.fecharRodada`, no início: `if (listas.isEmpty())` lança `IllegalStateException` | Fechar rodada sem listas pendentes: comprar um lote vazio no mercado ou repetir uma compra já confirmada | `fecharRodadaSemListasLancaIllegalState`, `fecharRodadaDuasVezesLancaIllegalStateNaSegunda` e `listasSaoConsumidasMesmoQuandoOSalvamentoFalha` (`b5b6b2f`, `ea6cbf3`) | Uma verificação por chamada; quem chama precisa tratar a exceção em vez de receber um resultado vazio |
| Asserção | | | | |
| Exceção com contexto | `SistemaCompras.fecharRodada`, laço de salvamento: `PersistenciaException` com protocolo e mercado na mensagem, a primeira falha como causa e as demais com `addSuppressed` | Compra já feita no mercado com pedidos não gravados e sem como reconciliar; falhas de persistência perdidas ou engolidas | `mensagemDaFalhaContemProtocoloENomeDoMercado`, `demaisFalhasFicamComoSuprimidas`, `ataqueBancoFalhandoEmTodosOsPedidosNaoPerdeNenhumaFalha` e `ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException` (`1362658`, `32c1a05`) | A mensagem expõe o protocolo e o nome do mercado (dado externo, não confiável; se for logada, precisa da sanitização da RN-11); a rodada continua encerrada mesmo com falha, então a reconciliação é manual |
| Cópia defensiva / imutabilidade | | | | |
| `try-with-resources` | | | | |
| Consulta parametrizada | | | | |
| Log seguro | | | | |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa._

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| | |
