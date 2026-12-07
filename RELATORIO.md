# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):**

| Nome | Matrícula | @usuário no Git |
|---|---|---|
| Arthur Gomes Oliveira | | @arthurgomes1290 |
| Eduardo Ribeiro Xavier | | @EduardoRibeiroXavier |
| Filipe Bressanelli | | @fbressa |
| Gabriel Augusto | | @gabrielaugusto23 |
| João Guilherme | | @JoaoGuilherme14 |
| Lucas Ricarte | | @Lucas-Ricarte |
| Mariana Pereira da Silva | | @marianaps2701 |
| Samuel Lobo | | @Samuelvlobo |

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura

**Antes:** `SistemaCompras.receberLista` guardava o mapa recebido sem validar nem copiar, e `fecharRodada` fazia tudo em um método de quase 90 linhas: somava em `double`, ignorava o frete, engolia qualquer `Throwable` dos mercados, dividia o frete por igual e salvava com SQL concatenado.

**Depois:** o contrato da seção 5 do enunciado ficou intacto (`ContratoApiTest`); por dentro, cada etapa tem uma responsabilidade:

```
receberLista ──> CompradorId (RN-01) + ListaCompras (RN-02, cópia defensiva)
fecharRodada ──> lote imutável (RN-03)
             ──> cotar(): Optional<Cotacao> por mercado (RN-04, RN-05)
             ──> ordena por total e nome (RN-06) ──> tentarComprar() com fail-over (RN-08)
             ──> DivisorMaiorResto: valores por SKU e frete (RN-07) ──> montarPedido() (RN-09)
             ──> salva em ordem, falhas viram PersistenciaException (RN-10) ──> PedidoRepositorio
```

- `CompradorId` e `ListaCompras`: objetos de valor que só existem se a entrada for válida (barricada).
- `Cotacao` (`record` privado): nome, preços copiados, frete e total já arredondados de um mercado válido.
- `DivisorMaiorResto`: repartição de centavos pelo método do maior resto.
- `PedidoRepositorioJdbc`: persistência no H2.

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | Campos públicos | SistemaCompras.java, campos mercados, repo e listas (linhas 11–13) | | | |
| 2 | obsessão por primitivos | SistemaCompras.java, linha 22, assinatura receberLista(String compradorId, Map<String, Integer> itens); linha 13, campo Map<String, Map<String, Integer>> listas; linha 27, listas.put(compradorId, itens) | Replace Primitive with Object (`CompradorId`, `ListaCompras`) na entrada de receberLista; o campo listas mantém o tipo original para não interferir no fecharRodada e na RN-07 | ContratoApiTest, CaracterizacaoEntradaTest, Rn01IdentificadorCompradorTest, Rn02ListaDeComprasTest, CaracterizacaoCompraTest | `5b6f92b` (CompradorId), `69ca7c9` (ListaCompras) |
| 3 | Exposição de estruturas internas | SistemaCompras.java, receberLista, linha 27: `listas.put(compradorId, itens)` (guarda o mesmo mapa recebido, sem cópia) | Cópia defensiva em `ListaCompras`: o mapa recebido é copiado antes da validação e guardado como `Collections.unmodifiableMap` | alterarMapaDepoisDeEnviarNaoAfetaOLote (a caracterização guardaOMesmoMapaRecebidoSemCopia ficou com `@Ignore`) | `f2830f0` (test), `52e24a3` (fix) |
| 4 | Null como sinal | SistemaCompras.java, receberLista, linhas 24 a 26: `if (itens == null) { return; }` | | listaNulaEhIgnoradaSemErro | |
| 5 | Dinheiro em `double` | `fecharRodada`, cotação: `double melhorTotal`, `double total`, `p.doubleValue()` | Substituição de `double` por `BigDecimal` com `arredondar` (2 casas, `HALF_EVEN`) | `Rn05TotalMercadoTest.arredondaCadaLinhaEOFreteComHalfEven` | `7e5bbe5` |
| 6 | Número mágico | `fecharRodada`: `double melhorTotal = 999999999` como "infinito" | Eliminado na RN-08, que guarda as cotações válidas em uma lista ordenada; na RN-04, o preço mínimo virou a constante `PRECO_MINIMO` (Replace Magic Number with Symbolic Constant) | `Rn08CompraFailoverTest`; `Rn04CotacaoTest.precoAbaixoDeUmCentavoDesqualifica`, `precoDeUmCentavoEhValido` | `4d6c270`, `909959b` |
| 7 | Comentário que mente | `fecharRodada`: `// frete a gente soma depois` (o frete nunca era somado) | Remove Comment, junto com a implementação da RN-05 | `Rn05TotalMercadoTest.freteEntraNaEscolhaDoMercado` (a caracterização `escolhaDoMercadoIgnoraOFrete` ficou com `@Ignore`) | `7e5bbe5` |
| 8 | Null como sinal | `fecharRodada`, cotação: preço `null` virava `total += 0` e o mercado sem o item vencia (`NullPointerException` depois) | Replace Null with Optional: `cotar()` devolve `Optional<Cotacao>`, vazio quando a cotação é inválida | `Rn04CotacaoTest.skuAusenteDesqualifica` (a caracterização `mercadoSemOItemVenceEOSistemaQuebra` ficou com `@Ignore`) | `909959b` |
| 9 | Método longo / responsabilidades misturadas | `fecharRodada` (validação da cotação dentro do laço) | Extract Method: `cotar(mercado, lote)` | `Rn04CotacaoTest` (17 testes) | `909959b` |

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | `Rn01IdentificadorCompradorTest` (presença, tamanho de 3 a 30, caracteres permitidos e ataques `ana\n`, dígitos árabes e cirílico) e a caracterização atualizada `rejeitaIdentificadorInvalido`, em `CaracterizacaoEntradaTest`. Limites aceitos em `e0253b4`; ataques em `63521f5` | `d01d155` (nulo/vazio), `b1eb706` (> 30), `197085e` (< 3), `77fe19b` (caracteres) | `ef31285`, `35af9fa`, `4f6a21c`, `d16441c` | Simplify Conditional Expression (`5557072`); Replace Magic Number with Symbolic Constant (`90a9e47`); Replace Magic Literal na regex do id, removendo as constantes de tamanho que ficaram sem uso (`90033c0`) |
| RN-02 | | | | |
| RN-03 | `Rn03LoteTest`: `loteEntregueAoMercadoEhImutavel` e o ataque `mercadoQueTentaAlterarOLoteEhDesqualificado`; caracterização `loteEntregueAoMercadoPodeSerAlterado` com `@Ignore` | `f5a74a1` | `047397e` | |
| RN-04 | `Rn04CotacaoTest` (17 testes): nome nulo/em branco, `RuntimeException` e `MercadoIndisponivelException` ao cotar e no frete, `Error` propaga, mapa nulo, SKU ausente, preço nulo, `0.009` e `0.01`, chaves extras, frete nulo/negativo/zero, ataque `precosSaoCopiadosNoInstanteDaCotacao` e `desqualificacaoEhRegistradaEmUmaLinha`; caracterizações `mercadoSemOItemVenceEOSistemaQuebra` e `errorAoCotarTambemEhEngolido` com `@Ignore` | `76338bd` | `909959b` | Extract Method `cotar()` e Replace Null with Optional no mesmo commit |
| RN-05 | `Rn05TotalMercadoTest`: `freteEntraNaEscolhaDoMercado`, `arredondaCadaLinhaEOFreteComHalfEven` (proteção: já passava após a RN-07); caracterização `escolhaDoMercadoIgnoraOFrete` com `@Ignore` | `42e693e` | `7e5bbe5` | |
| RN-06 | `Rn06DesempateTest`: `noEmpateVenceOMenorNomeMesmoSendoOUltimoDaLista`, `empateEhNoTotalComFreteJaArredondado`, `comparacaoUsaStringCompareTo`; caracterização `noEmpateVenceOPrimeiroDaLista` com `@Ignore` | `b9b1c19` | `f33430b` | |
| RN-07 | `DivisorMaiorRestoTest`: `reparteMilCentavosEntrePesosUmDoisQuatro`, `empateDosRestosVaiParaOrdemAlfabetica`, `reparteQuandoSomaDosPesosEhZero`, `valorPorSkuEhRepartidoProporcionalmenteAQuantidadePedida`, `freteEhRepartidoProporcionalmenteAoSubtotal` | 430a906, f188029, a759ea7
0554c7e, 8907875 | af6eeca, f2fd1eb, 3441d72, 27e6092 | 7b273f7, cdd53ee |
| RN-08 | `Rn08CompraFailoverTest`: `seOMaisBaratoFalhaCompraNoSegundoMaisBarato()`, `runtimeExceptionNaCompraTambemPassaParaOProximo()`, `protocoloNuloContaComoFalhaEPassaParaOProximo()`, `protocoloEmBrancoContaComoFalhaEPassaParaOProximo()`, `nenhumaCotacaoValidaLancaSemCotacaoValida()`, `todasAsComprasFalhamLancaCompraNaoRealizada()`, `depoisDeSemCotacaoValidaAsListasContinuamPendentes()`, `depoisDeCompraNaoRealizadaAsListasContinuamPendentes()`, `errorNaCompraPropagaENaoTentaOutroMercado()`, `loteEntregueAoComprarEhImutavel()`, `precosEntreguesAoComprarSaoImutaveis()`, `precosEntreguesAoComprarSoTemOsSkusDoLote()` | fe53844, 2f4dd50, 4e61f58 | e15a203, 4d6c270 | |
| RN-09 | `Rn09FormatoResultadoTest`: `pedidosVemOrdenadosPorComprador()`, `todosOsValoresTemEscalaDois()`, `totalDoPedidoEhSubtotalMaisFrete()` | 9a8fd85 | d5df663 | 22ec75c |
| RN-10 | `Rn10EncerramentoTest`: `fecharRodadaSemListasLancaIllegalState`, `fecharRodadaDuasVezesLancaIllegalStateNaSegunda`, `depoisDoEncerramentoCompradorPodeEnviarNovaLista` (proteção), `listasSaoConsumidasMesmoQuandoOSalvamentoFalha`, `pedidosSaoSalvosEmOrdemCrescenteDeComprador`, `falhaDeUmPedidoNaoImpedeOSalvamentoDosDemais`, `mensagemDaFalhaContemProtocoloENomeDoMercado`, `causaEhAPrimeiraFalhaNaOrdemDeComprador` (proteção), `demaisFalhasFicamComoSuprimidas` e os ataques `ataqueBancoFalhandoEmTodosOsPedidosNaoPerdeNenhumaFalha` e `ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException`; caracterizações atualizadas `fecharRodadaSemListasLancaIllegalState` e `falhaAoSalvarUmPedidoNaoInterrompeOsSeguintes`, em `CaracterizacaoPersistenciaTest` | `b5b6b2f` (encerramento), `486b196` (ordem e falha isolada), `1362658` (mensagem, causa, suprimidas e ataques) | `ea6cbf3` (IllegalStateException e TreeMap), `0283c24` (clear após a compra e salvamento tolerante a falhas), `32c1a05` (mensagem com protocolo e mercado e falhas suprimidas) | |
| RN-11 | `Rn11SegurancaTest`: `buscaComSqlInjectionNaoDevolvePedidosDeOutrasPessoas`, `mercadoComAspasPontoEVirgulaESqlVoltaIdentico`, `mercadoComComandoSqlNaoAlteraOutrosPedidos` (ataque), `buscaComIdForaDoFormatoNaoDevolvePedidos`, `buscaComComandoSqlNoIdNaoAlteraOBanco` (ataque, proteção), `mercadoComQuebraDeLinhaNoNomeGeraLogEmUmaLinhaSo` (ataque) e `receberListaNaoRegistraAEntradaBrutaDoUsuario`; caracterizações atualizadas `buscaComSqlInjectionNaoDevolvePedidosDeOutrasPessoas` e `mercadoComAspasEhSalvoLiteralmente`, em `CaracterizacaoPersistenciaTest` | `73e8871` (injeção na busca), `b8731e2` (dados literais no salvar), `f3d5cf8` (id fora do formato), `a7ee1f2` (logs) | `72096a4` (busca parametrizada), `6cdd239` (salvar parametrizado), `25452bf` (lista vazia para id inválido, com Extract Method `CompradorId.ehValido`), `dff8d16` (`java.util.logging` com sanitização) | |
| RN-12 | `Rn12ImutabilidadeTest`: `listaDePedidosDoResultadoEhImutavel`, `itensDoPedidoSaoImutaveis` (proteção: já passava, porque a `ListaCompras` já entregava o mapa imutável), `valoresPorSkuDoPedidoSaoImutaveis` e o ataque `alterarMapaEntregueAoPedidoDepoisNaoAfetaOPedido`; `Rn12PersistenciaJdbcTest`: `construtorCriaOEsquemaSeNaoExistir` (proteção), `construtorComFalhaDeBancoLancaPersistenciaException`, `repositorioNuncaFechaAConexao` (proteção), `salvarDevolveOAutocommitLigadoQuandoAchouLigado` e `...DesligadoQuandoAchouDesligado` (proteções), `falhaNoSalvarViraPersistenciaExceptionComCausaSql`, `falhaNoSalvarDevolveOAutocommitAoModoOriginal`, `falhaNoItemDesfazOPedidoInteiro`, `salvarComConexaoFechadaLancaPersistenciaException`, `buscarComConexaoFechadaLancaPersistenciaException`, `recursosJdbcSaoFechadosNoCaminhoFeliz`, `recursosJdbcSaoFechadosQuandoOSalvarFalha` e os ataques `bancoSemATabelaDeItensNaoDeixaPedidoPelaMetade` e `recursosJdbcSaoFechadosQuandoABuscaFalhaNoMeio`; caracterização atualizada `listaDePedidosDoResultadoNaoPodeSerAlteradaPorFora`, em `CaracterizacaoPersistenciaTest` | `c84383a` (imutabilidade), `e46e2ba` (repositório JDBC) | `629bd47` (getters imutáveis e setters com cópia), `3491536` (transação, `PersistenciaException` e recursos fechados) | |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | `SistemaCompras.receberLista`, validação do identificador com `FORMATO_ID_COMPRADOR` e `matches()` | Identificador malicioso ou fora do formato entrando no sistema | `Rn01IdentificadorCompradorTest`, ataques `ana\n`, dígitos árabes e cirílico (`63521f5`) | Uma verificação de regex por chamada; mensagem genérica, que não diz qual parte do id está errada |
| Barricada (sistema externo) | `SistemaCompras.cotar`: valida nome, preços (≥ 0,01 para cada SKU do lote) e frete (≥ 0); captura só `MercadoIndisponivelException` e `RuntimeException`, deixando `Error` propagar; desqualificação registrada em `WARNING` com mensagem genérica | Mercado que devolve lixo, preço absurdo, frete negativo ou lança exceção vencendo a rodada; `Error` da JVM tratado como "mercado ruim" | `Rn04CotacaoTest` (`precoAbaixoDeUmCentavoDesqualifica`, `freteNegativoDesqualifica`, `errorAoCotarPropaga`, `desqualificacaoEhRegistradaEmUmaLinha`) (`76338bd`, `909959b`) | Um mercado com um único SKU faltando sai da disputa inteira; o log não diz qual mercado foi desqualificado nem por quê |
| Fail fast / pré-condição | `SistemaCompras.fecharRodada`, no início: `if (listas.isEmpty())` lança `IllegalStateException` | Fechar rodada sem listas pendentes: comprar um lote vazio no mercado ou repetir uma compra já confirmada | `fecharRodadaSemListasLancaIllegalState`, `fecharRodadaDuasVezesLancaIllegalStateNaSegunda` e `listasSaoConsumidasMesmoQuandoOSalvamentoFalha` (`b5b6b2f`, `ea6cbf3`) | Uma verificação por chamada; quem chama precisa tratar a exceção em vez de receber um resultado vazio |
| Asserção | | | | |
| Exceção com contexto | `SistemaCompras.fecharRodada`, laço de salvamento: `PersistenciaException` com protocolo e mercado na mensagem, a primeira falha como causa e as demais com `addSuppressed` | Compra já feita no mercado com pedidos não gravados e sem como reconciliar; falhas de persistência perdidas ou engolidas | `mensagemDaFalhaContemProtocoloENomeDoMercado`, `demaisFalhasFicamComoSuprimidas`, `ataqueBancoFalhandoEmTodosOsPedidosNaoPerdeNenhumaFalha` e `ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException` (`1362658`, `32c1a05`) | A mensagem expõe o protocolo e o nome do mercado (dado externo, não confiável; se for logada, precisa da sanitização da RN-11); a rodada continua encerrada mesmo com falha, então a reconciliação é manual |
| Cópia defensiva / imutabilidade | `ListaCompras` (cópia antes de validar, guardada com `unmodifiableMap`); `fecharRodada` entrega `Map.copyOf(lote)` aos mercados; `cotar` copia os preços na hora, só com os SKUs do lote; `Pedido` e `ResultadoRodada`: getters devolvem `Collections.unmodifiableMap`/`unmodifiableList` e os setters do `Pedido` copiam o mapa recebido | Chamador alterando a lista depois de validada; mercado alterando o lote que os outros mercados recebem; mercado trocando o preço depois de cotar; quem recebe o resultado apagando pedidos ou itens, ou quem entregou o mapa ao `Pedido` alterando-o depois | `alterarMapaDepoisDeEnviarNaoAfetaOLote` (`f2830f0`); `mercadoQueTentaAlterarOLoteEhDesqualificado` (`f5a74a1`); `precosSaoCopiadosNoInstanteDaCotacao` (`76338bd`); `listaDePedidosDoResultadoEhImutavel`, `valoresPorSkuDoPedidoSaoImutaveis`, `alterarMapaEntregueAoPedidoDepoisNaoAfetaOPedido` (`c84383a`, `629bd47`) | Uma cópia de mapa por lista, por cotação e por setter do `Pedido`; quem tentar alterar o objeto devolvido recebe `UnsupportedOperationException`. Os `Pedido` dentro da lista continuam mutáveis pelos setters |
| `try-with-resources` | `PedidoRepositorioJdbc`: construtor, `inserirPedido`, `inserirItens`, `buscarPorComprador` e `carregarItens` (`Statement`, `PreparedStatement` e `ResultSet`); a conexão não é fechada, porque é emprestada | Cursor e statement abertos acumulando no banco quando a consulta falha no meio; conexão do chamador fechada por quem não a abriu | `recursosJdbcSaoFechadosNoCaminhoFeliz`, `recursosJdbcSaoFechadosQuandoOSalvarFalha`, `recursosJdbcSaoFechadosQuandoABuscaFalhaNoMeio` (conexão espiã que conta o que ficou aberto) e `repositorioNuncaFechaAConexao` (`e46e2ba`, `3491536`) | Mais código para aninhar os blocos; cada método do repositório declara `throws SQLException` internamente e só a borda converte em `PersistenciaException` |
| Consulta parametrizada | `PedidoRepositorioJdbc.salvar` e `buscarPorComprador`: `PreparedStatement` com `?` nas 4 consultas com dados (inclusive a de itens, contra injeção de segunda ordem) | SQL injection: id `x' OR '1'='1` devolvendo pedidos de todos; nome de mercado com `'); DELETE FROM pedido; --` apagando pedidos de outros clientes; aspas quebrando o INSERT e o pedido sumindo | `buscaComSqlInjectionNaoDevolvePedidosDeOutrasPessoas`, `mercadoComAspasPontoEVirgulaESqlVoltaIdentico`, `mercadoComComandoSqlNaoAlteraOutrosPedidos`, `buscaComComandoSqlNoIdNaoAlteraOBanco` (`73e8871`, `b8731e2`, `72096a4`, `6cdd239`) | Praticamente nenhum: um objeto por consulta (o de itens é preparado uma vez e reutilizado). O `CREATE TABLE` do construtor segue com `Statement`, pois não recebe dados |
| Log seguro | `SistemaCompras`: `Logger` de `java.util.logging`; mercado desqualificado registrado em WARNING com mensagem fixa, sem o nome vindo do mercado; `receberLista` deixou de imprimir a lista recebida | *Log injection* (nome de mercado com `\n` forjando uma linha falsa no log) e vazamento da entrada bruta do usuário | `mercadoComQuebraDeLinhaNoNomeGeraLogEmUmaLinhaSo` e `receberListaNaoRegistraAEntradaBrutaDoUsuario`, com handler no logger raiz (`a7ee1f2`, `dff8d16`) | O log não diz qual mercado foi desqualificado (troca consciente: o nome é dado externo, não confiável); os `printStackTrace` do repositório e do `comprar()` ficaram para a RN-12 e a RN-08 |

## 5. Onde NÃO aplicamos defesa (e por quê)

1. **`Error` nunca é capturado** (`cotar`, `tentarComprar`, laço de salvamento). Falta de memória ou erro de ligação é problema da JVM, não "mercado ruim" nem "banco ruim"; tratá-lo como falha comum esconderia o problema e deixaria o sistema rodando em estado incerto (RN-04, RN-08). Testes: `errorAoCotarPropaga`, `errorNaCompraPropagaENaoTentaOutroMercado`, `ataqueErrorDoRepositorioPropagaSemVirarPersistenciaException`.
2. **Dentro da barricada, os dados não são validados de novo.** Depois que `ListaCompras` e `CompradorId` aceitaram a entrada, `fecharRodada`, `DivisorMaiorResto` e `montarPedido` confiam nos SKUs, quantidades e identificadores. Revalidar em cada método privado só repetiria a regra em vários lugares, sem proteger contra nada novo.
3. **O número de casas decimais do preço não é limitado.** A RN-04 diz que o preço pode ter qualquer número de casas; o sistema só arredonda a linha (RN-05). Rejeitar `1.004` seria uma regra inventada.
4. **Frete zero é aceito**, e chaves extras no mapa de preços são ignoradas em vez de desqualificar o mercado, porque a RN-04 permite as duas coisas. Testes: `freteZeroEhValido`, `chavesExtrasSaoIgnoradas`.
5. **Não usamos `assert` para regras de negócio.** As asserções podem ser desligadas (`-ea`), então tudo que o enunciado exige é verificado com exceção, que vale sempre.

## 6. Decisões difíceis e divergências do grupo

1. **O que fazer com um teste de caracterização quando a regra é implementada.** Alternativas usadas no grupo: comentar o teste (`valoresSaemComUmaCasaDecimal`, em `CaracterizacaoCompraTest`), reescrevê-lo para o comportamento novo (`CaracterizacaoPersistenciaTest`, RN-10) ou marcá-lo com `@Ignore` e um motivo que aponta para o teste novo (`CaracterizacaoEntradaTest`, RN-02). Critério que prevaleceu nas regras seguintes (RN-03 a RN-06): `@Ignore` com motivo, porque o comportamento antigo continua documentado e o JUnit mostra o teste como ignorado, em vez de sumir do relatório de execução.
2. **De onde vem o `totalLote`.** A primeira versão da RN-05 usava o total do mercado vencedor; a RN-07/RN-09 (#37, #40) o calculava como soma dos totais dos pedidos. As duas formas dão o mesmo valor, porque a RN-07 exige que a soma dos pedidos seja exatamente o total do lote. Critério: manter a soma dos pedidos, que já estava na `main`, e reescrever a RN-05 em cima dela; o teste `arredondaCadaLinhaEOFreteComHalfEven` protege a igualdade.
3. **Ordem de integração quando vários PRs mexiam em `fecharRodada`.** RN-07, RN-09 e RN-08 chegaram empilhadas (#37 → #40 → #41) e conflitavam com a RN-05. Critério: integrar primeiro a maior mudança (#41, que leva as outras duas) e adaptar a menor em cima dela, para que o conflito fosse resolvido por quem tinha o diff menor.
4. **Refatorar `fecharRodada` antes ou depois das regras.** A issue #5 (separar o método) poderia vir antes do TDD. Critério: seção 7-A do enunciado (caracterizar antes de refatorar) e o prazo; as extrações foram feitas junto com cada regra (`cotar`, `tentarComprar`, `montarPedido`, `compradoresEmOrdem`), e a separação completa ficou como limitação (seção 7).

## 7. Limitações conhecidas

- **`fecharRodada` ainda é longo** (cota, compra, fraciona e salva no mesmo método), apesar dos métodos extraídos. A issue #5 não foi concluída.
- **Campos públicos e estado estático continuam** em `SistemaCompras` (`mercados`, `repo`, `listas`, `static int contador`) e em `ResultadoRodada`; `Pedido` ainda tem setters.
- **`nome()` do mercado vencedor é lido de novo** ao montar o resultado (`vencedor.nome()`). O nome validado fica guardado na `Cotacao`, mas não é ele que vai para o pedido; um mercado hostil pode devolver outro nome na segunda chamada.
- **Mercados lentos não têm tempo limite.** O enunciado diz que os mercados "podem demorar", mas nenhuma regra define um limite; uma chamada que nunca volta trava a rodada.
- **Sem proteção para acesso concorrente** a `SistemaCompras` (duas threads chamando `receberLista` e `fecharRodada` ao mesmo tempo).
- **Desvios de processo no histórico:** o commit `refactor` `7b273f7` alterou testes (a seção 8 do enunciado proíbe isso); `784c53a`, `e15a203`, `27e6092` e `8907875` não seguem o formato `tipo:` das mensagens; a branch da RN-08 tem commits de merge entre os de teste e implementação.

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| Arthur Gomes Oliveira | Caracterização da persistência (`cd9023b`); RN-10 completa: `Rn10EncerramentoTest`, `IllegalStateException`, salvamento tolerante a falhas e `PersistenciaException` com contexto (`b5b6b2f` a `32c1a05`); RN-11 (PR #39) |
| Eduardo Ribeiro Xavier | Caracterização da divisão do frete (`640cc0d`); RN-07: `DivisorMaiorResto` e o exemplo do apêndice (`430a906`, `af6eeca`, `f188029`); RN-08: `Rn08CompraFailoverTest` e fail-over (`fe53844` a `4d6c270`); RN-09: ordenação e formato (`9a8fd85`, `d5df663`, `22ec75c`) |
| Filipe Bressanelli | Repositório, build e `test.ps1`; dublês `MercadoFalso` e `RepositorioEmMemoria` (`30f6205`); caracterização da cotação (`8ad00a4`, `8475a54`, com Gabriel); RN-03, RN-04, RN-05 e RN-06 (`f5a74a1` a `f33430b`, RN-03 e RN-06 com Gabriel); revisão e integração dos PRs |
| Gabriel Augusto | Coautor da caracterização da cotação (`8ad00a4`, `8475a54`) e dos smells da Dupla 2 (issue #8) e da RN-03 e RN-06 (`f5a74a1`, `047397e`, `b9b1c19`, `f33430b`) |
| João Guilherme | Caracterização da compra (`ea7d89e`, `abf524e`, `d9df1b0`, `bb7f280`); RN-07: peso zero, valor por SKU e frete proporcional ao subtotal (`a759ea7` a `cdd53ee`); primeira versão do fail-over da RN-08 (`e15a203`) |
| Lucas Ricarte | Caracterização da entrada (`4f1c728`); RN-01 e RN-02 com um ciclo `test:`/`feat:` por condição (`d01d155` a `e67a294`); refatorações Replace Magic Number, Simplify Conditional, Extract Variable e Replace Primitive with Object (`CompradorId`, `ListaCompras`); cópia defensiva da lista (`f2830f0`, `52e24a3`) |
| Mariana Pereira da Silva | Caracterização do resultado mutável, da rodada sem listas e da falha de persistência (`f4538b0`) |
| Samuel Lobo | Caracterização de SKU, quantidade e mapa sem cópia (`325b261`); RN-01: formato com regex e ataques com quebra de linha, dígitos árabes e cirílico (`77fe19b`, `d16441c`, `63521f5`, `90033c0`); relatório da RN-01 e barricada |
