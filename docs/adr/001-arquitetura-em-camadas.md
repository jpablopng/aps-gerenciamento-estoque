    # ADR 001: Arquitetura em camadas

**Status:** Aceita

## Contexto

O sistema precisa separar as regras do estoque do console e da forma de gravar os dados. Assim dá
para testar as regras sem console nem arquivo, e trocar a persistência (memória ou arquivo) sem
reescrever os casos de uso.

## Decisão

O código fica em quatro pacotes, e cada um só depende dos que estão abaixo dele:

| Pacote | Responsabilidade | Principais classes |
|---|---|---|
| `controller` | Interação com o usuário e saída no console e no log | `DemonstracaoEstoque`, `AlertaConsole`, `AlertaLogAdapter` |
| `service` | Casos de uso UC01 a UC04, autorização, alerta e política de reposição | `EstoqueService`, `EstoqueFacade`, `PoliticaReposicao` |
| `repository` | Contrato de persistência e suas implementações | `EstoqueRepository`, `Transacao`, `EstoqueEmArquivo`, `EstoqueEmMemoria` |
| `model` | Entidades, objetos de valor, estados e regras do domínio | `Produto`, `Quantidade`, `SaldoEstoque`, `Reserva`, `Movimentacao`, `Usuario`, `Perfil` |

O `Main` só cria e conecta os componentes. As dependências (repositório, política de reposição,
ouvintes e relógio) são passadas pelo construtor. O controller fala apenas com a `EstoqueFacade`.

## Alternativas consideradas

- **Tudo no `Main` ou no console:** mais rápido de escrever, mas mistura regra com tela e não dá
  para testar as regras sozinhas.
- **O controller usar o repositório direto:** espalharia as regras de saldo e reserva pelo console.

## Consequências

- Os testes do serviço usam `EstoqueEmMemoria` e um relógio fixo, sem console nem arquivo.
- A troca da memória pelo arquivo mudou só o `Main`; serviço e controller ficaram iguais.
- Há mais classes e pacotes do que um programa desse tamanho exigiria.
