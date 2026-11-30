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
Na versão inicial (commit `8a09097`), o `Main` conectava o `EstoqueService` ao repositório `EstoqueEmMemoria`. Todos os produtos, saldos, reservas e movimentações existiam apenas na RAM e eram perdidos ao encerrar o programa, sem proteção contra falhas de gravação.

### Antes (`Main.java` e `EstoqueEmMemoria.java`)

```java
// Main.java (antes)
EstoqueService estoque = new EstoqueService(
        new EstoqueEmMemoria(), new ReposicaoAteNivelAlvo(2));
```

```java
// EstoqueEmMemoria.java (antes — persiste apenas nos mapas em memória)
@Override
public synchronized <T> T emTransacao(Function<Transacao, T> trabalho) {
    Rascunho rascunho = new Rascunho();
    T resultado = trabalho.apply(rascunho);
    rascunho.confirmar();
    return resultado;
}
```

### Depois (`Main.java` e `EstoqueEmArquivo.java` — commit `bff3b19`)

```java
// Main.java (depois)
Path arquivoEstoque = Path.of("dados", "runtime", "estoque.txt");
EstoqueService estoque = new EstoqueService(
        new EstoqueEmArquivo(arquivoEstoque), new ReposicaoAteNivelAlvo(2));
```

```java
// EstoqueEmArquivo.java (depois — gravação protegida antes de confirmar memória)
@Override
public synchronized <T> T emTransacao(Function<Transacao, T> trabalho) {
    Rascunho rascunho = new Rascunho();
    T resultado = trabalho.apply(rascunho);
    EstadoEstoque proximoEstado = rascunho.gerarSnapshot();
    gravarProtegido(FormatoArquivoEstoque.serializar(proximoEstado));
    rascunho.confirmar();
    return resultado;
}

private void gravarProtegido(String conteudo) {
    byte[] dados = conteudo.getBytes(StandardCharsets.UTF_8);
    Path diretorio = arquivo.getParent();
    Path temporario = null;
    boolean movido = false;
    try {
        if (diretorio != null) {
            Files.createDirectories(diretorio);
        }
        temporario = Files.createTempFile(diretorio, arquivo.getFileName().toString() + ".", ".tmp");
        escreverESincronizar(temporario, dados); // FileChannel.force(true)
        substituirArquivo(temporario, arquivo);  // Files.move(..., ATOMIC_MOVE)
        movido = true;
    } catch (IOException e) {
        throw new FalhaDePersistenciaException("Falha ao gravar arquivo de estoque: " + arquivo, e);
    } finally {
        if (!movido && temporario != null) {
            try {
                Files.deleteIfExists(temporario);
            } catch (IOException ignored) {
            }
        }
    }
}
```

Hoje o `Main` cria o mesmo `EstoqueEmArquivo`, mas entrega para a `EstoqueFacade` em vez de usar o `EstoqueService` direto.

### Ganhos obtidos
- **Continuidade após reinício:** produtos, saldos, reservas, histórico de movimentações e contadores de IDs são recarregados automaticamente de `dados/runtime/estoque.txt`.
- **Proteção contra corrupção:** escrita completa em `.tmp` + `FileChannel.force(true)` + substituição atômica preserva o arquivo anterior caso ocorra falha no meio da gravação.
- **Baixo acoplamento mantido:** `EstoqueService` não precisou de alteração alguma porque depende apenas da interface `EstoqueRepository`.
- **Cobertura de testes:** 8 testes em `EstoqueEmArquivoTest` validam recuperação após reinício, rollback, gravação protegida e arquivo corrompido.
