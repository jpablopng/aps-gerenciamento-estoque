# Validação: defeitos intencionais e antes/depois

Este documento registra a validação prática da suíte de testes automatizados (JUnit 5 / Maven Surefire) por meio de dois defeitos intencionais injetados e revertidos, além de uma melhoria real aplicada ao projeto com comparação de código antes e depois.

---

## 1. Defeitos intencionais e testes que pegam cada um

Metodologia: cada defeito foi inserido isoladamente no código de produção, a suíte completa (`mvn test`, 62 testes na época) foi executada para comprovar a detecção, e em seguida o defeito foi revertido. Depois disso entraram a Facade, o Adapter e a nova política de reposição, e a suíte passou a ter 70 testes; os dois defeitos continuam sendo detectados pelos mesmos testes.

### Defeito 1 — Validação de estoque ignorando unidades reservadas

- **Local:** `src/main/java/br/ufpb/aps/estoque/model/SaldoEstoque.java` (`exigirDisponivel`)
- **Regra violada:** RN03 — reserva e saída direta só podem consumir o saldo **disponível** (`físico - reservado`), nunca unidades já reservadas.
- **Defeito injetado:** trocar a comparação de `disponivel.menorQue(quantidade)` para `fisico.menorQue(quantidade)`.

```diff
     private void exigirDisponivel(Quantidade quantidade, String acao) {
         Quantidade disponivel = disponivel();
-        if (disponivel.menorQue(quantidade)) {
+        if (fisico.menorQue(quantidade)) {
             throw new EstoqueInsuficienteException(String.format(
```

- **Testes que pegaram o defeito (4 falhas em 62 testes):**
  - `SaldoEstoqueTest.reservarAcimaDoDisponivelFalha`
  - `SaldoEstoqueTest.saidaDiretaRespeitaReservado`
  - `EstoqueServiceTest.reservaAcimaDoDisponivel`
  - `EstoqueServiceTest.saidaAcimaDoDisponivel`

- **Evidência real (`mvn test`):**

```text
[ERROR] Failures:
[ERROR]   SaldoEstoqueTest.reservarAcimaDoDisponivelFalha:50 Unexpected exception type thrown, expected: <br.ufpb.aps.estoque.model.EstoqueInsuficienteException> but was: <java.lang.IllegalStateException>
[ERROR]   SaldoEstoqueTest.saidaDiretaRespeitaReservado:65 Unexpected exception type thrown, expected: <br.ufpb.aps.estoque.model.EstoqueInsuficienteException> but was: <java.lang.IllegalStateException>
[ERROR]   EstoqueServiceTest.reservaAcimaDoDisponivel:137 Unexpected exception type thrown, expected: <br.ufpb.aps.estoque.model.EstoqueInsuficienteException> but was: <java.lang.IllegalStateException>
[ERROR]   EstoqueServiceTest.saidaAcimaDoDisponivel:148 Unexpected exception type thrown, expected: <br.ufpb.aps.estoque.model.EstoqueInsuficienteException> but was: <java.lang.IllegalStateException>
[INFO]
[ERROR] Tests run: 62, Failures: 4, Errors: 0, Skipped: 0
```

- **Motivo da captura:** sem validar contra o disponível, a operação avança com quantidade inválida e viola a invariante interna (`Reservado maior que o físico`), deixando de lançar a exceção de negócio esperada (`EstoqueInsuficienteException`). Após a reversão, os 62 testes voltaram a passar.

---

### Defeito 2 — Confirmar estado em memória antes de concluir a gravação em disco

- **Local:** `src/main/java/br/ufpb/aps/estoque/repository/arquivo/EstoqueEmArquivo.java` (`emTransacao`)
- **Regra violada:** consistência transacional entre memória e arquivo em caso de falha na gravação protegida.
- **Defeito injetado:** chamar `rascunho.confirmar()` antes de `gravarProtegido(...)`.

```diff
     @Override
     public synchronized <T> T emTransacao(Function<Transacao, T> trabalho) {
         Rascunho rascunho = new Rascunho();
         T resultado = trabalho.apply(rascunho);
         EstadoEstoque proximoEstado = rascunho.gerarSnapshot();
+        rascunho.confirmar();
         gravarProtegido(FormatoArquivoEstoque.serializar(proximoEstado));
-        rascunho.confirmar();
         return resultado;
     }
```

- **Testes que pegaram o defeito (2 falhas em 62 testes):**
  - `EstoqueEmArquivoTest.falhaNaEscritaPreservaArquivoOriginal`
  - `EstoqueEmArquivoTest.falhaNaSubstituicaoPreservaArquivoOriginal`

- **Evidência real (`mvn test`):**

```text
[ERROR] Failures:
[ERROR]   EstoqueEmArquivoTest.falhaNaEscritaPreservaArquivoOriginal:225 expected: <true> but was: <false>
[ERROR]   EstoqueEmArquivoTest.falhaNaSubstituicaoPreservaArquivoOriginal:262 expected: <true> but was: <false>
[INFO]
[ERROR] Tests run: 62, Failures: 2, Errors: 0, Skipped: 0
```

- **Motivo da captura:** quando ocorre `IOException` durante a escrita no arquivo temporário ou na substituição do arquivo final, a memória já havia recebido o produto `P2` que não foi persistido em disco, fazendo `assertTrue(repo.buscarProduto("P2").isEmpty())` falhar. Após a reversão, os 62 testes voltaram a passar.

---

## 2. Melhoria no projeto: antes e depois

### Problema anterior
Na versão da Parcial 02 (commit `8a09097`), quem usava o estoque precisava conhecer e montar várias peças: o `Main` criava o `EstoqueService`, escolhia a política de reposição e registrava os ouvintes de alerta um a um, e a `DemonstracaoEstoque` dependia diretamente do `EstoqueService`. Qualquer mudança no serviço ou na forma de montar o sistema obrigava a mexer na camada de interação.

### Antes (`Main.java` e `DemonstracaoEstoque.java`, commit `8a09097`)

```java
EstoqueService estoque = new EstoqueService(new EstoqueEmMemoria(), new ReposicaoAteNivelAlvo(2));
estoque.adicionarOuvinte(new AlertaConsole(System.out));

new DemonstracaoEstoque(estoque, System.out).executar();
```

```java
public DemonstracaoEstoque(EstoqueService estoque, PrintStream saida) { ... }
```

### Depois (`EstoqueFacade`, commit `ccadd4f`, e versão atual do `Main`)

```java
public EstoqueFacade(EstoqueRepository repositorio, PoliticaReposicao politica,
                     AlertaEstoqueListener... ouvintes) {
    this.servico = new EstoqueService(repositorio, politica);
    for (AlertaEstoqueListener ouvinte : ouvintes) {
        servico.adicionarOuvinte(ouvinte);
    }
}
```

```java
EstoqueFacade estoque = new EstoqueFacade(new EstoqueEmArquivo(arquivoEstoque),
        new ReposicaoAteNivelAlvo(2),
        new AlertaConsole(System.out),
        new AlertaLogAdapter(loggerDeAlertas(pastaDados.resolve("alertas.log"))));
```

```java
public MenuConsole(EstoqueFacade estoque, InputStream entrada, PrintStream saida) { ... }
public DemonstracaoEstoque(EstoqueFacade estoque, PrintStream saida) { ... }
```

### Ganhos obtidos
- **Menos acoplamento:** `MenuConsole` e `DemonstracaoEstoque` dependem só da `EstoqueFacade`; não conhecem `EstoqueService`, `PoliticaReposicao`, `AlertaEstoqueListener` nem o repositório.
- **Prova na prática:** quando a persistência em arquivo entrou (`bff3b19`), a troca de `EstoqueEmMemoria` por `EstoqueEmArquivo` foi feita só no `Main`. Depois, o console interativo foi criado usando apenas a Facade, sem precisar saber como o sistema é montado.
- **Regras continuam no lugar certo:** a Facade só repassa as chamadas; permissões, saldo e alerta seguem no `EstoqueService`.
- **Cobertura de testes:** `EstoqueFacadeTest` verifica o fluxo completo pela Facade, o alerta chegando ao ouvinte passado no construtor e que as permissões dos perfis continuam valendo.
