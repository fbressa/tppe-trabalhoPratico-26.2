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
| 2 | obsessão por primitivos | SistemaCompras.java, linha 22, assinatura receberLista(String compradorId, Map<String, Integer> itens); linha 13, campo Map<String, Map<String, Integer>> listas; linha 27, listas.put(compradorId, itens) | | | 
| 3 | Exposição de estruturas internas | SistemaCompras.java, receberLista, linha 27: `listas.put(compradorId, itens)` (guarda o mesmo mapa recebido, sem cópia) | | guardaOMesmoMapaRecebidoSemCopia | |
| 4 | Null como sinal | SistemaCompras.java, receberLista, linhas 24 a 26: `if (itens == null) { return; }` | | listaNulaEhIgnoradaSemErro | |

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | | | | |
| RN-02 | | | | |
| RN-03 | | | | |
| RN-04 | | | | |
| RN-05 | | | | |
| RN-06 | | | | |
| RN-07 | `DivisorMaiorRestoTest`: `reparteMilCentavosEntrePesosUmDoisQuatro`, `empateDosRestosVaiParaOrdemAlfabetica`, `reparteQuandoSomaDosPesosEhZero`, `valorPorSkuEhRepartidoProporcionalmenteAQuantidadePedida` | 430a906, f188029, a759ea7, 0554c7e | af6eeca, f2fd1eb, 3441d72 | 7b273f7 |
| RN-08 | `Rn08CompraFailoverTest`: `seOMaisBaratoFalhaCompraNoSegundoMaisBarato()`, `runtimeExceptionNaCompraTambemPassaParaOProximo()`, `protocoloNuloContaComoFalhaEPassaParaOProximo()`, `protocoloEmBrancoContaComoFalhaEPassaParaOProximo()`, `nenhumaCotacaoValidaLancaSemCotacaoValida()`, `todasAsComprasFalhamLancaCompraNaoRealizada()`, `depoisDeSemCotacaoValidaAsListasContinuamPendentes()`, `depoisDeCompraNaoRealizadaAsListasContinuamPendentes()`, `errorNaCompraPropagaENaoTentaOutroMercado()`, `loteEntregueAoComprarEhImutavel()`, `precosEntreguesAoComprarSaoImutaveis()`, `precosEntreguesAoComprarSoTemOsSkusDoLote()` | fe53844, 2f4dd50, 4e61f58 | e15a203, 4d6c270 | |
| RN-09 | `Rn09FormatoResultadoTest`: `pedidosVemOrdenadosPorComprador()`, `todosOsValoresTemEscalaDois()`, `totalDoPedidoEhSubtotalMaisFrete()` | 9a8fd85 | d5df663 | 22ec75c |
| RN-10 | | | | |
| RN-11 | | | | |
| RN-12 | | | | |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | | | | |
| Fail fast / pré-condição | | | | |
| Asserção | | | | |
| Exceção com contexto | | | | |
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
