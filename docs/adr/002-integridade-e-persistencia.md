# ADR 002: Integridade do saldo e persistência em arquivo com gravação protegida

**Status:** Aceita

## Contexto

A principal queixa do cliente era que "o estoque não bate". Cada operação altera o saldo e grava
uma movimentação no histórico; se algo falhar no meio, o saldo e o histórico ficam diferentes. Os
dados também precisam continuar depois que o programa é fechado, sem que uma queda durante a
gravação estrague o arquivo.

## Decisão

- `SaldoEstoque` guarda o **físico** e o **reservado**. O **disponível** é sempre calculado
  (físico − reservado), nunca gravado (RN02).
- `Quantidade` não aceita valor negativo, e reserva ou saída acima do disponível lança
  `EstoqueInsuficienteException` (RN02, RN03).
- Toda escrita passa por `EstoqueRepository.emTransacao`: saldo, reserva e movimentação são
  gravados juntos ou nada é gravado (RN05).
- `EstoqueEmArquivo` grava o estado completo em `dados/runtime/estoque.txt` (texto UTF-8). A
  gravação é protegida: escreve num arquivo temporário na mesma pasta, força a escrita em disco
  (`FileChannel.force`) e só então substitui o original. A memória só é atualizada depois que o
  arquivo foi gravado.
- Os dados fictícios ficam em `dados/demo` e são copiados para `dados/runtime` na primeira
  execução. O programa nunca altera `dados/demo`, e `--resetar` volta a eles.

## Alternativas consideradas

- **Banco de dados (SQLite):** daria transações prontas, mas exigiria dependência e configuração
  a mais para o volume de uma loja pequena.
- **Gravar só a linha que mudou (append):** mais rápido, mas uma queda no meio deixaria o arquivo
  pela metade.
- **Guardar o disponível como um terceiro número:** ele poderia ficar diferente de físico − reservado.

## Consequências

- O último registro do histórico sempre mostra o saldo atual (`EstoqueServiceTest.historicoBateComSaldo`).
- Falhas na escrita ou na substituição preservam o arquivo anterior e a memória
  (`EstoqueEmArquivoTest.falhaNaEscritaPreservaArquivoOriginal`, `falhaNaSubstituicaoPreservaArquivoOriginal`).
- Os dados voltam depois de reiniciar (`EstoqueEmArquivoTest.recuperaDadosAposReiniciar`).
- O arquivo inteiro é reescrito a cada operação. Para o volume da loja isso é rápido, mas não
  serviria para milhares de operações por segundo.
- Só um processo deve usar o arquivo por vez.
