# Gerenciamento de Estoque

**Universidade Federal da Paraíba | Campus IV**
Ciência da Computação e Sistemas de Informação
Disciplina: Análise e Projeto de Sistemas (2026.2)
Professor: Dr. Dorgival Netto
Tema: Gerenciamento de Estoque

## Identificação da equipe

* **Equipe:** Grupo 01
* **Repositório:** https://github.com/jpablopng/aps-gerenciamento-estoque
* **Branch principal:** `main`

| Foto | Nome completo | E-mail institucional | Usuário GitHub |
|:---:|---|---|---|
| <img src="docs/fotos/pablo.jpg" width="90" alt="João Pablo da Silva"> | João Pablo da Silva | joao.pablo@dcx.ufpb.br | [@jpablopng](https://github.com/jpablopng) |
| <img src="docs/fotos/luigi.jpg" width="90" alt="Luigi Truglio Amarante Chaves"> | Luigi Truglio Amarante Chaves | luigi.truglio@dcx.ufpb.br | [@luigidcx](https://github.com/luigidcx) e [@luigitruglioac](https://github.com/luigitruglioac) |
| <img src="docs/fotos/alex.jpg" width="90" alt="Alex Renovato"> | Alex Renovato | alex.renovato@dcx.ufpb.br | [@AlexRenovato](https://github.com/AlexRenovato) |
| <img src="docs/fotos/pedro.jpg" width="90" alt="Pedro Filho"> | Pedro Filho | pedro.fernandes@dcx.ufpb.br | [@PedroFernandes-fa](https://github.com/PedroFernandes-fa) |

## Objetivo do sistema

Controlar o estoque de uma loja de eletrônicos separando o **estoque físico** (o que está na
prateleira) do **estoque disponível** (o físico menos o que já foi reservado para clientes).
O sistema registra entrada, reserva e saída de produtos, impede reservar ou retirar mais do que
está disponível, impede confirmar a mesma reserva duas vezes e avisa quando um produto chega ao
estoque mínimo, sugerindo quanto comprar de acordo com uma política de reposição que pode ser trocada.

## Origem dos requisitos

* **Documentação anterior:** projeto de Modelagem de Dados da equipe (Notion "Flow Dev's"), com a
  entrevista do cliente, o documento de requisitos (US01 a US20, RN01 a RN07) e o backlog.
* **O que foi revisto ou adaptado:**
  * O projeto original era um caixa com estoque (Flow PDV). Para a disciplina, o foco passou a ser
    o desafio do tema **Gerenciamento de Estoque**: estoque físico e disponível, reserva e saída.
  * Venda, pagamento (Pix e cartão) e faturamento ficaram fora desta versão.
  * Ficaram do projeto original: cadastro de produto, entrada de mercadoria, estoque que nunca fica
    negativo e alerta de estoque mínimo.
  * Entraram a reserva com confirmação única, a política de reposição substituível e os perfis
    Operador e Gerente.

## Escopo implementado

### Casos de uso

| Caso de uso | Ator | Resumo |
|---|---|---|
| UC01 Cadastrar produto | Gerente | Cadastra código, nome e estoque mínimo. Recusa código repetido |
| UC02 Registrar entrada | Operador, Gerente | Soma a quantidade recebida ao físico e ao disponível |
| UC03 Reservar produto | Operador, Gerente | Reserva parte do disponível. Depois a reserva é **confirmada** (sai do físico) ou **cancelada** (volta ao disponível), uma única vez |
| UC04 Registrar saída direta | Operador, Gerente | Retira do estoque sem reserva prévia, usando só o disponível |

Em UC02, UC03 e UC04 o sistema confere o estoque mínimo depois da operação e dispara o alerta.
UC03 e UC04 vão além de cadastro e consulta.

### Regras de negócio

| Regra | Descrição | Tipo |
|---|---|---|
| RN01 | O código do produto é único, o estoque mínimo não é negativo e toda quantidade movimentada é maior que zero | Consistência dos dados |
| RN02 | Disponível = físico − reservado. Nenhum dos valores pode ficar negativo | Consistência dos dados |
| RN03 | Reserva e saída direta só podem usar o **disponível**, nunca unidades já reservadas | Desafio do tema |
| RN04 | Uma reserva nasce ATIVA e vira CONFIRMADA ou CANCELADA uma única vez. Repetir a confirmação é recusado sem alterar o estoque | Mudança de estado |
| RN05 | Saldo e movimentação são gravados juntos: se algo falhar no meio, nada é gravado | Consistência dos dados |
| RN06 | Quando o disponível chega ao estoque mínimo, o sistema alerta e sugere a compra conforme a política de reposição em uso | Política de negócio com alternativas |
| RN07 | Cada operação só é executada se o perfil do usuário permitir | Autorização |

### Perfis de acesso

O `EstoqueService` confere a permissão antes de validar os dados e antes de gravar qualquer coisa.
Se o perfil não permitir, a operação é recusada com `AcessoNegadoException` e o estoque não muda.

| Operação | Operador | Gerente |
|---|:---:|:---:|
| Registrar entrada | Sim | Sim |
| Reservar e cancelar reserva | Sim | Sim |
| Registrar saída e confirmar reserva | Sim | Sim |
| Cadastrar produto | Não | Sim |
| Trocar a política de reposição | Não | Sim |

Consultar saldo e histórico não exige permissão.

### Limitações conhecidas

* Não há edição nem exclusão de produto.
* Não há login com senha: o perfil (Gerente ou Operador) e o nome são escolhidos no início do menu, sem autenticação.
* Sem venda, pagamento e faturamento, que eram do projeto original.

## Arquitetura

Java 17, Maven e arquitetura em camadas. As dependências são passadas pelo construtor, então dá
para trocar a persistência e a política de reposição nos testes sem mexer no domínio.

| Pacote | Responsabilidade | Principais classes |
|---|---|---|
| `model` | Entidades, objetos de valor, estados e regras do domínio | `Produto`, `Quantidade`, `SaldoEstoque`, `Reserva`, `StatusReserva`, `Movimentacao`, `Usuario`, `Perfil`, `Permissao` |
| `service` | Casos de uso, autorização, alerta e política de reposição | `EstoqueService`, `EstoqueFacade`, `PoliticaReposicao` e implementações, `AlertaEstoqueListener` |
| `repository` | Contrato de persistência e implementações | `EstoqueRepository`, `Transacao`, `EstoqueEmArquivo`, `EstoqueEmMemoria` |
| `controller` | Interação com o usuário e saída no console | `MenuConsole`, `DemonstracaoEstoque`, `AlertaConsole`, `AlertaLogAdapter` |

O `Main` só cria e conecta os componentes. O controller fala apenas com a `EstoqueFacade` e nunca
acessa o repositório.

### Persistência

Os dados ficam em `dados/runtime/estoque.txt`. A gravação é protegida: o sistema escreve tudo num
arquivo temporário e só depois substitui o original. Se a gravação falhar, o arquivo anterior
continua intacto. Os alertas também ficam registrados em `dados/runtime/alertas.log`.

### Dados fictícios de demonstração

O arquivo `dados/demo/estoque.txt` traz um estoque fictício, no mesmo formato do arquivo de
execução, com 7 produtos de uma loja de eletrônicos e colecionáveis e um histórico que passa por
todas as operações:

| Código | Produto | Mínimo | Físico | Reservado | Situação |
|---|---|:---:|:---:|:---:|---|
| `TEC-MEC` | Teclado mecânico ABNT2 | 3 | 10 | 0 | Entrada e saída direta |
| `MOU-SF` | Mouse sem fio | 5 | 20 | 3 | Reserva 3 ativa |
| `HDS-USB` | Headset USB com microfone | 2 | 6 | 0 | Reserva 1 confirmada |
| `CAB-HDMI` | Cabo HDMI 2 metros | 10 | 40 | 0 | Reserva 2 cancelada |
| `SSD-480` | SSD 480 GB | 4 | 4 | 0 | No estoque mínimo |
| `FIG-DRG` | Action figure Dragão Dourado (edição limitada) | 1 | 4 | 0 | Só entrada |
| `CRD-BST` | Booster de card game colecionável | 6 | 18 | 0 | Entrada e saída direta |

O programa nunca altera `dados/demo`. Na primeira execução, ou sempre que `dados/runtime` não
existir, ele copia `dados/demo/estoque.txt` para `dados/runtime/estoque.txt` e trabalha nessa
cópia. O `DadosDemonstracaoTest` confere que, nesses dados, cada saldo bate com o histórico e com
as reservas ativas.

## Padrões de projeto

| Padrão | Categoria | Problema | Classes e métodos | Benefício | Teste |
|---|---|---|---|---|---|
| **Strategy** | Comportamento | O critério de reposição muda conforme a loja, e não pode ficar preso num `if` dentro do serviço | `PoliticaReposicao` com `ReposicaoAteNivelAlvo`, `ReposicaoPorLoteFixo` e `ReposicaoAteMinimo`. Usada em `EstoqueService.verificarEstoqueMinimo` e trocada em `trocarPoliticaReposicao` | Política nova entra sem alterar o serviço | `PoliticaReposicaoTest`, `ReposicaoAteMinimoTest` |
| **Observer** | Comportamento | O serviço precisa avisar do estoque mínimo sem saber quem vai mostrar o aviso | `AlertaEstoqueListener`, `EstoqueService.adicionarOuvinte`, `AlertaConsole`, `AlertaLogAdapter` | Novos destinos para o alerta sem mexer no serviço | `EstoqueServiceTest.alertaAoAtingirMinimo` |
| **Facade** | Estrutural | O controller precisaria montar e conhecer serviço, política e ouvintes | `EstoqueFacade`, usada por `Main`, `MenuConsole` e `DemonstracaoEstoque` | O controller depende de uma classe só. Trocar a persistência muda só o `Main` | `EstoqueFacadeTest` |
| **Adapter** | Estrutural | Registrar os alertas num arquivo de log usando o `java.util.logging.Logger`, cuja interface é diferente da `AlertaEstoqueListener` | `AlertaLogAdapter` implementa `AlertaEstoqueListener` e repassa para `Logger.log` | A biblioteca de log é usada como ouvinte sem alterar o serviço nem a biblioteca | `AlertaLogAdapterTest` |

Alternativas consideradas: um `switch` com o tipo de política no serviço (Strategy), chamar o
console direto do serviço (Observer), o controller usar o `EstoqueService` direto (Facade) e
escrever o arquivo de log à mão dentro de um ouvinte (Adapter).

### Extensão com Strategy

A política `ReposicaoAteMinimo` (compra só o que falta para passar do mínimo) foi adicionada depois
das outras duas.

* **Acrescentado:** `ReposicaoAteMinimo` e `ReposicaoAteMinimoTest`.
* **Modificado:** só o passo 11 da `DemonstracaoEstoque`, para mostrar a nova política.
* **Reutilizado sem mudança:** `PoliticaReposicao`, `EstoqueService`, `EstoqueFacade`, `AlertaEstoque` e os ouvintes.

## Diagrama de classes

![Diagrama de classes: domínio](docs/uml/diagrama-dominio.png)

![Diagrama de classes: serviço, repositório e padrões](docs/uml/diagrama-camadas.png)

## Como executar

Requisitos: Java 17 e Maven.

```bash
git clone https://github.com/jpablopng/aps-gerenciamento-estoque.git
cd aps-gerenciamento-estoque

mvn test
mvn -q compile exec:java
```

Na primeira execução, o sistema copia os dados fictícios de `dados/demo` para `dados/runtime` e
abre o **menu interativo** no console.

### Menu interativo

Ao iniciar, o menu pergunta quem está operando (Gerente ou Operador) e um nome (Enter usa o nome do
perfil). Depois o usuário escolhe a operação:

| Opção | Operação | Quem pode |
|:---:|---|---|
| 1 | Cadastrar produto | Gerente |
| 2 | Dar entrada | Operador, Gerente |
| 3 | Reservar | Operador, Gerente |
| 4 | Confirmar reserva | Operador, Gerente |
| 5 | Cancelar reserva | Operador, Gerente |
| 6 | Dar saída | Operador, Gerente |
| 7 | Consultar saldo | Todos |
| 8 | Trocar usuário | Todos |
| 0 | Sair | Todos |

Opções inválidas, texto no lugar de número e quantidades negativas mostram uma mensagem e voltam ao
menu. Erros de regra de negócio (acesso negado, estoque insuficiente, reserva já confirmada) também
aparecem como mensagem, sem derrubar o programa, e o alerta de estoque mínimo continua sendo exibido.
Para testar com os dados fictícios, consulte o saldo de um produto como `TEC-MEC` ou `MOU-SF`.

### Roteiro de demonstração

Para rodar o roteiro fixo, use o argumento `--demo`:

```bash
mvn -q compile exec:java -Dexec.args="--demo"
```

O roteiro usa o produto `MON-24` (Monitor 24 polegadas): cadastro, entrada, reserva, tentativas
acima do disponível, confirmação duplicada, alerta, troca de política e acesso negado. Ao executar
de novo, ele mostra os dados recuperados do arquivo, provando a persistência.

### Como resetar os dados

Resetar apaga tudo o que foi gerado em `dados/runtime` (estoque e log de alertas) e volta aos dados
fictícios de `dados/demo`. Na próxima execução, o menu abre com os dados fictícios de volta e, com `--demo`, o roteiro da
demonstração roda do começo.

* **Pelo Maven:** rode o programa com o argumento `--resetar`:

  ```bash
  mvn -q compile exec:java -Dexec.args="--resetar"
  ```

* **Pelo IntelliJ:** em **Run → Edit Configurations...**, na configuração do `Main`, escreva
  `--resetar` em **Program arguments** e execute. Depois apague o argumento para as próximas execuções.

* **Apagando a pasta:** apague `dados/runtime` e execute de novo. Os dados de `dados/demo` são
  copiados outra vez.

  ```bash
  rm -rf dados/runtime                      # Linux, macOS ou Git Bash
  Remove-Item -Recurse -Force dados\runtime # PowerShell
  ```

## Testes

Os testes usam JUnit 5 e rodam com `mvn test`. Cobrem as regras RN01 a RN07, com casos de sucesso,
violação, valores de fronteira, acesso negado, transição de estado proibida, falha no meio da
gravação e recuperação após reiniciar.

| Classe de teste | O que verifica |
|---|---|
| `QuantidadeTest`, `SaldoEstoqueTest`, `ReservaTest` | Regras do domínio (RN01 a RN04) |
| `EstoqueServiceTest` | Casos de uso, alerta, política e tudo ou nada (RN01 a RN06) |
| `ControleAcessoTest` | Perfis e acesso negado (RN07) |
| `EstoqueEmArquivoTest`, `EstoqueEmMemoriaTest` | Persistência, gravação protegida e recuperação |
| `DadosDemonstracaoTest` | Dados fictícios de `dados/demo` consistentes, primeira carga e reset |
| `PoliticaReposicaoTest`, `ReposicaoAteMinimoTest` | Strategy e a extensão |
| `EstoqueFacadeTest`, `AlertaLogAdapterTest` | Facade e Adapter |
| `MenuConsoleTest` | Menu interativo: fluxo do Gerente, reserva, confirmação e cancelamento, saída, acesso negado, entradas inválidas, troca de usuário e fim da entrada |

## Documentação complementar

- [Matriz de rastreabilidade: UC01 a UC04 e RN01 a RN07 ligados ao código e aos testes](docs/rastreabilidade.md)
- [ADR 001: Arquitetura em camadas](docs/adr/001-arquitetura-em-camadas.md)
- [ADR 002: Integridade do saldo e persistência em arquivo com gravação protegida](docs/adr/002-integridade-e-persistencia.md)
- [ADR 003: Padrões de projeto](docs/adr/003-padroes-de-projeto.md)
- [ADR 004: Perfis de acesso e autorização no serviço](docs/adr/004-perfis-e-autorizacao.md)
- [Validação: defeitos intencionais e antes/depois](docs/validacao.md)
- [Declaração de uso de IA](docs/uso-ia.md)
