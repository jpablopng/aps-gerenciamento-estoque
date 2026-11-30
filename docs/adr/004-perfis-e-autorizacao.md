# ADR 004: Perfis de acesso e autorização no serviço

**Status:** Aceita

## Contexto

Na entrevista, o cliente disse que não precisa de níveis de acesso. Mesmo assim, cadastrar produto
e trocar a política de reposição afetam o estoque inteiro e não devem ficar com quem só opera o
dia a dia (RN07).

## Decisão

- Dois perfis (`Perfil`): **Operador** faz entrada, reserva e saída (UC02 a UC04). **Gerente** faz
  tudo isso e também cadastra produto (UC01) e troca a política de reposição.
- As ações protegidas ficam no enum `Permissao`. O `Usuario` guarda o nome e o perfil.
- O `EstoqueService` confere a permissão na primeira linha de cada operação, antes de validar os
  dados e antes de gravar. Se não puder, lança `AcessoNegadoException` e nada muda.
- O usuário é passado como parâmetro em cada operação. Consultar saldo e histórico é livre.

## Alternativas consideradas

- **Checar no controller:** outra forma de entrada poderia pular a checagem.
- **Guardar o usuário logado dentro do serviço:** o mesmo serviço atende os dois perfis e a
  política de reposição é compartilhada.

## Consequências

- A regra fica num lugar só e é testada em `ControleAcessoTest`.
- A `EstoqueFacade` só repassa o usuário, sem repetir a regra (`EstoqueFacadeTest.mantemPermissoes`).
- Toda chamada precisa informar o usuário.
- Ainda não há login com senha: um usuário de cada perfil é criado pela própria aplicação.
