# ADR 003: Padrões de projeto

**Status:** Aceita

## Contexto

Algumas partes do sistema mudam com frequência ou precisam ser trocadas sem mexer no resto: o
critério de reposição, quem é avisado do estoque mínimo, a forma de o console chamar o estoque e o
uso de uma biblioteca de log com interface diferente da do sistema.

## Decisão

Usamos quatro padrões GoF de duas categorias:

| Padrão | Categoria | Onde | Para quê |
|---|---|---|---|
| Strategy | Comportamental | `PoliticaReposicao`, `ReposicaoAteNivelAlvo`, `ReposicaoPorLoteFixo`, `ReposicaoAteMinimo` | Trocar o critério de reposição sem mudar o serviço (RN06) |
| Observer | Comportamental | `AlertaEstoqueListener`, `EstoqueService.adicionarOuvinte`, `AlertaConsole`, `AlertaLogAdapter` | Avisar quem se inscreveu quando o disponível chega ao estoque mínimo (RN06) |
| Facade | Estrutural | `EstoqueFacade` | Ser o ponto único de entrada do controller no estoque |
| Adapter | Estrutural | `AlertaLogAdapter` | Usar o `java.util.logging.Logger` como ouvinte de alertas, sem alterar o serviço nem a biblioteca |

## Alternativas consideradas

- **`switch` com o tipo de política dentro do serviço:** cada política nova obrigaria a mexer no serviço.
- **O serviço chamar o console direto:** prenderia a regra à tela.
- **O controller usar o `EstoqueService` direto:** o controller teria que montar serviço, política e ouvintes.
- **Escrever o arquivo de log à mão dentro de um ouvinte:** repetiria o que a biblioteca de log já faz.

## Consequências

- A política `ReposicaoAteMinimo` entrou depois sem mudar `PoliticaReposicao`, `EstoqueService`
  nem `EstoqueFacade` (`ReposicaoAteMinimoTest.trocaSemMudarOServico`).
- Um novo destino para o alerta é um novo ouvinte, sem mudar o serviço.
- O controller depende de uma classe só, a `EstoqueFacade`.
- Há mais indireção, e a fachada repete as operações do serviço.
