# Matriz de rastreabilidade

Liga cada caso de uso (UC01 a UC04) e cada regra de negócio (RN01 a RN07) do [README](../README.md)
ao código que a implementa e aos testes que a verificam. Os caminhos são relativos a
`src/main/java/br/ufpb/aps/estoque` (código) e `src/test/java/br/ufpb/aps/estoque` (testes).

## Casos de uso

| Caso de uso | Ator | Regras | Código | Testes |
|---|---|---|---|---|
| UC01 Cadastrar produto | Gerente | RN01, RN07 | `service/EstoqueFacade.cadastrarProduto` → `service/EstoqueService.cadastrarProduto`, `model/Produto` | `EstoqueServiceTest.produtoDuplicado`, `EstoqueServiceTest.estoqueMinimoNegativo`, `ControleAcessoTest.gerenteFazTudo`, `ControleAcessoTest.operadorNaoCadastraProduto` |
| UC02 Registrar entrada | Operador, Gerente | RN01, RN02, RN05, RN06, RN07 | `service/EstoqueFacade.darEntrada` → `service/EstoqueService.registrarEntrada`, `model/SaldoEstoque.comEntrada` | `EstoqueServiceTest.entrada`, `EstoqueServiceTest.quantidadeInvalida`, `EstoqueServiceTest.produtoInexistente`, `SaldoEstoqueTest.entradaAumentaFisico` |
| UC03 Reservar produto (confirmar ou cancelar) | Operador, Gerente | RN02, RN03, RN04, RN05, RN06, RN07 | `service/EstoqueFacade.reservar`, `confirmarReserva`, `cancelarReserva` → `service/EstoqueService.reservar`, `confirmarReserva`, `cancelarReserva`; `model/SaldoEstoque.comReserva`, `comSaidaDaReserva`, `semReserva`; `model/Reserva.confirmada`, `cancelada` | `EstoqueServiceTest.reserva`, `EstoqueServiceTest.reservaAcimaDoDisponivel`, `EstoqueServiceTest.confirmarReserva`, `EstoqueServiceTest.confirmacaoDuplicada`, `EstoqueServiceTest.cancelarReserva`, `EstoqueServiceTest.reservaInexistente`, `EstoqueFacadeTest.fluxoCompleto` |
| UC04 Registrar saída direta | Operador, Gerente | RN01, RN02, RN03, RN05, RN06, RN07 | `service/EstoqueFacade.darSaida` → `service/EstoqueService.registrarSaida`, `model/SaldoEstoque.comSaidaDireta` | `EstoqueServiceTest.saidaAcimaDoDisponivel`, `EstoqueServiceTest.alertaAoAtingirMinimo`, `SaldoEstoqueTest.saidaDiretaRespeitaReservado` |

## Regras de negócio

| Regra | Descrição | Código | Testes | Decisão |
|---|---|---|---|---|
| RN01 | Código do produto único, estoque mínimo não negativo e toda quantidade movimentada maior que zero | `service/EstoqueService.cadastrarProduto`, `service/EstoqueService.quantidadePositiva` | `EstoqueServiceTest.produtoDuplicado`, `EstoqueServiceTest.estoqueMinimoNegativo`, `EstoqueServiceTest.quantidadeInvalida` | [ADR 002](adr/002-integridade-e-persistencia.md) |
| RN02 | Disponível = físico − reservado; nenhum valor pode ficar negativo | `model/SaldoEstoque.disponivel`, `model/SaldoEstoque` (construtor), `model/Quantidade.de`, `model/Quantidade.subtrair` | `SaldoEstoqueTest.disponivelEhFisicoMenosReservado`, `SaldoEstoqueTest.reservadoNaoPassaDoFisico`, `QuantidadeTest.rejeitaNegativa`, `QuantidadeTest.subtrairAcimaDoDisponivelFalha` | [ADR 002](adr/002-integridade-e-persistencia.md) |
| RN03 | Reserva e saída direta só usam o disponível, nunca unidades já reservadas | `model/SaldoEstoque.comReserva`, `model/SaldoEstoque.comSaidaDireta` (`EstoqueInsuficienteException`) | `SaldoEstoqueTest.reservarTodoODisponivel`, `SaldoEstoqueTest.reservarAcimaDoDisponivelFalha`, `SaldoEstoqueTest.saidaDiretaRespeitaReservado`, `EstoqueServiceTest.reservaAcimaDoDisponivel`, `EstoqueServiceTest.saidaAcimaDoDisponivel` | [ADR 002](adr/002-integridade-e-persistencia.md) |
| RN04 | A reserva nasce ATIVA e vira CONFIRMADA ou CANCELADA uma única vez; repetir é recusado sem alterar o estoque | `model/Reserva.confirmada`, `model/Reserva.cancelada`, `model/Reserva.exigirAtiva` (`OperacaoJaConcluidaException`), `model/StatusReserva` | `ReservaTest.comecaAtiva`, `ReservaTest.confirmar`, `ReservaTest.confirmacaoDuplicada`, `ReservaTest.estadosFinais`, `EstoqueServiceTest.confirmacaoDuplicada`, `EstoqueServiceTest.cancelarReserva` | [ADR 002](adr/002-integridade-e-persistencia.md) |
| RN05 | Saldo e movimentação são gravados juntos: se algo falhar no meio, nada é gravado | `repository/EstoqueRepository.emTransacao`, `repository/arquivo/EstoqueEmArquivo.emTransacao`, `repository/arquivo/EstoqueEmArquivo.gravarProtegido`, `repository/memoria/EstoqueEmMemoria` | `EstoqueServiceTest.entradaComFalhaNaoDeixaRegistroParcial`, `EstoqueServiceTest.confirmacaoComFalhaNaoDeixaRegistroParcial`, `EstoqueServiceTest.historicoBateComSaldo`, `EstoqueEmMemoriaTest.descartaAoFalhar`, `EstoqueEmArquivoTest.rollbackPreservaArquivoEMemoria`, `EstoqueEmArquivoTest.falhaNaEscritaPreservaArquivoOriginal`, `EstoqueEmArquivoTest.falhaNaSubstituicaoPreservaArquivoOriginal` | [ADR 002](adr/002-integridade-e-persistencia.md) |
| RN06 | Quando o disponível chega ao estoque mínimo, o sistema alerta e sugere a compra conforme a política em uso | `service/EstoqueService.verificarEstoqueMinimo`, `service/EstoqueService.trocarPoliticaReposicao`, `service/PoliticaReposicao` e implementações, `service/AlertaEstoqueListener`, `controller/AlertaConsole`, `controller/AlertaLogAdapter` | `EstoqueServiceTest.alertaAoAtingirMinimo`, `EstoqueServiceTest.naoAlertaAcimaDoMinimo`, `EstoqueServiceTest.reservaDisparaAlerta`, `EstoqueServiceTest.trocarPolitica`, `PoliticaReposicaoTest` (todos), `ReposicaoAteMinimoTest` (todos), `EstoqueFacadeTest.avisaOuvinte`, `AlertaLogAdapterTest.alertaViraAviso` | [ADR 003](adr/003-padroes-de-projeto.md) |
| RN07 | Cada operação só é executada se o perfil do usuário permitir | `model/Perfil.pode`, `model/Permissao`, `service/EstoqueService.exigirPermissao` (`AcessoNegadoException`) | `ControleAcessoTest` (todos), `EstoqueFacadeTest.mantemPermissoes` | [ADR 004](adr/004-perfis-e-autorizacao.md) |

## Decisões de arquitetura

- [ADR 001: Arquitetura em camadas](adr/001-arquitetura-em-camadas.md)
- [ADR 002: Integridade do saldo e persistência em arquivo com gravação protegida](adr/002-integridade-e-persistencia.md)
- [ADR 003: Padrões de projeto](adr/003-padroes-de-projeto.md)
- [ADR 004: Perfis de acesso e autorização no serviço](adr/004-perfis-e-autorizacao.md)
