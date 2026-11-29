package br.ufpb.aps.estoque.repository.arquivo;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.StatusReserva;
import br.ufpb.aps.estoque.model.TipoMovimentacao;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.FalhaDePersistenciaException;
import br.ufpb.aps.estoque.service.EstoqueService;
import br.ufpb.aps.estoque.service.ReposicaoAteNivelAlvo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class EstoqueEmArquivoTest {

    @TempDir
    Path tempDir;

    private final Clock relogioFixo = Clock.fixed(Instant.parse("2026-11-29T10:15:30Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("Dados e sequências de IDs continuam após reiniciar o repositório")
    void recuperaDadosAposReiniciar() {
        Path arquivo = tempDir.resolve("estoque.txt");
        LocalDateTime agora = LocalDateTime.of(2026, 11, 29, 10, 15, 30);

        EstoqueEmArquivo antes = new EstoqueEmArquivo(arquivo);
        antes.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P1", "Teclado Mecânico", Quantidade.de(3)));
            SaldoEstoque saldo = SaldoEstoque.de("P1", Quantidade.de(10), Quantidade.de(2));
            tx.salvarSaldo(saldo);

            long idAtiva = tx.proximoIdReserva();
            Reserva ativa = Reserva.nova(idAtiva, "P1", Quantidade.de(2), agora);
            tx.salvarReserva(ativa);

            long idConfirmada = tx.proximoIdReserva();
            Reserva confirmada = Reserva.nova(idConfirmada, "P1", Quantidade.de(3), agora).confirmada();
            tx.salvarReserva(confirmada);

            long idCancelada = tx.proximoIdReserva();
            Reserva cancelada = Reserva.nova(idCancelada, "P1", Quantidade.de(1), agora).cancelada();
            tx.salvarReserva(cancelada);

            tx.registrarMovimentacao(Movimentacao.de(
                    tx.proximoIdMovimentacao(), TipoMovimentacao.ENTRADA, Quantidade.de(10), null, agora, saldo));
            tx.registrarMovimentacao(Movimentacao.de(
                    tx.proximoIdMovimentacao(), TipoMovimentacao.RESERVA, Quantidade.de(2), idAtiva, agora, saldo));
            return null;
        });

        // Simula reinício criando uma nova instância apontando para o mesmo arquivo
        EstoqueEmArquivo depois = new EstoqueEmArquivo(arquivo);

        Produto produto = depois.buscarProduto("P1").orElseThrow();
        assertEquals("Teclado Mecânico", produto.nome());
        assertEquals(Quantidade.de(3), produto.estoqueMinimo());

        SaldoEstoque saldo = depois.buscarSaldo("P1").orElseThrow();
        assertEquals(Quantidade.de(10), saldo.fisico());
        assertEquals(Quantidade.de(2), saldo.reservado());
        assertEquals(Quantidade.de(8), saldo.disponivel());

        assertEquals(StatusReserva.ATIVA, depois.buscarReserva(1L).orElseThrow().status());
        assertEquals(StatusReserva.CONFIRMADA, depois.buscarReserva(2L).orElseThrow().status());
        assertEquals(StatusReserva.CANCELADA, depois.buscarReserva(3L).orElseThrow().status());
        assertEquals(agora, depois.buscarReserva(1L).orElseThrow().criadaEm());

        List<Movimentacao> movs = depois.movimentacoesDo("P1");
        assertEquals(2, movs.size());
        assertNull(movs.get(0).reservaId());
        assertEquals(1L, movs.get(1).reservaId());

        long proximoReserva = depois.emTransacao(tx -> tx.proximoIdReserva());
        long proximoMov = depois.emTransacao(tx -> tx.proximoIdMovimentacao());
        assertEquals(4L, proximoReserva);
        assertEquals(3L, proximoMov);
    }

    @Test
    @DisplayName("Fluxo completo no EstoqueService sobrevive a reinício do programa")
    void recuperaFluxoCompletoDoServicoAposReiniciar() {
        Path arquivo = tempDir.resolve("dados").resolve("estoque.txt");
        Usuario gerente = new Usuario("Gerente", Perfil.GERENTE);
        Usuario operador = new Usuario("Operador", Perfil.OPERADOR);

        EstoqueService servicoAntes = new EstoqueService(
                new EstoqueEmArquivo(arquivo), new ReposicaoAteNivelAlvo(2), relogioFixo);
        servicoAntes.cadastrarProduto(gerente, "MON-24", "Monitor 24\"", 3);
        servicoAntes.registrarEntrada(operador, "MON-24", 10);
        Reserva reservaAtiva = servicoAntes.reservar(operador, "MON-24", 4);
        Reserva reservaCancelada = servicoAntes.reservar(operador, "MON-24", 2);
        servicoAntes.cancelarReserva(operador, reservaCancelada.id());

        // Reinício: novo repositório e novo serviço lendo o mesmo arquivo
        EstoqueService servicoDepois = new EstoqueService(
                new EstoqueEmArquivo(arquivo), new ReposicaoAteNivelAlvo(2), relogioFixo);

        SaldoEstoque saldoRecuperado = servicoDepois.saldo("MON-24");
        assertEquals(Quantidade.de(10), saldoRecuperado.fisico());
        assertEquals(Quantidade.de(4), saldoRecuperado.reservado());
        assertEquals(Quantidade.de(6), saldoRecuperado.disponivel());
        assertEquals(4, servicoDepois.movimentacoes("MON-24").size());

        // Confirma a reserva que estava ativa antes do reinício
        servicoDepois.confirmarReserva(operador, reservaAtiva.id());
        SaldoEstoque saldoFinal = servicoDepois.saldo("MON-24");
        assertEquals(Quantidade.de(6), saldoFinal.fisico());
        assertEquals(Quantidade.ZERO, saldoFinal.reservado());
        assertEquals(5, servicoDepois.movimentacoes("MON-24").size());
        assertEquals(5L, servicoDepois.movimentacoes("MON-24").get(4).id());
    }

    @Test
    @DisplayName("Erro no meio da transação não altera o arquivo nem a memória")
    void rollbackPreservaArquivoEMemoria() throws IOException {
        Path arquivo = tempDir.resolve("estoque.txt");
        EstoqueEmArquivo repo = new EstoqueEmArquivo(arquivo);
        repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P1", "Mouse", Quantidade.de(1)));
            tx.salvarSaldo(SaldoEstoque.vazio("P1"));
            return null;
        });
        String conteudoAntes = Files.readString(arquivo, StandardCharsets.UTF_8);

        assertThrows(IllegalStateException.class, () -> repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P2", "Headset", Quantidade.de(2)));
            tx.proximoIdReserva();
            throw new IllegalStateException("falha no meio");
        }));

        assertTrue(repo.buscarProduto("P2").isEmpty());
        assertEquals(conteudoAntes, Files.readString(arquivo, StandardCharsets.UTF_8));
        long proximoId = repo.emTransacao(tx -> tx.proximoIdReserva());
        assertEquals(1L, proximoId);
    }

    @Test
    @DisplayName("Gravação protegida escreve em arquivo temporário e substitui sem deixar sobras")
    void gravacaoProtegidaUsaTemporarioESubstitui() throws IOException {
        Path arquivo = tempDir.resolve("estoque.txt");
        AtomicBoolean escreveuEmTemporario = new AtomicBoolean(false);
        AtomicBoolean substituiuDoTemporario = new AtomicBoolean(false);

        EstoqueEmArquivo repo = new EstoqueEmArquivo(arquivo) {
            @Override
            protected void escreverESincronizar(Path temporario, byte[] dados) throws IOException {
                assertNotEquals(arquivo.toAbsolutePath().normalize(), temporario);
                assertEquals(arquivo.toAbsolutePath().normalize().getParent(), temporario.getParent());
                assertTrue(temporario.getFileName().toString().endsWith(".tmp"));
                super.escreverESincronizar(temporario, dados);
                escreveuEmTemporario.set(true);
            }

            @Override
            protected void substituirArquivo(Path temporario, Path destino) throws IOException {
                assertTrue(Files.exists(temporario));
                super.substituirArquivo(temporario, destino);
                substituiuDoTemporario.set(true);
            }
        };

        repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P1", "SSD 1TB", Quantidade.de(2)));
            tx.salvarSaldo(SaldoEstoque.vazio("P1"));
            return null;
        });

        assertTrue(escreveuEmTemporario.get());
        assertTrue(substituiuDoTemporario.get());
        assertEquals(List.of(arquivo), listarArquivos(tempDir));
    }

    @Test
    @DisplayName("Falha durante gravação no temporário mantém arquivo original intacto e remove temporário")
    void falhaNaEscritaPreservaArquivoOriginal() throws IOException {
        Path arquivo = tempDir.resolve("estoque.txt");
        AtomicBoolean falhar = new AtomicBoolean(false);

        EstoqueEmArquivo repo = new EstoqueEmArquivo(arquivo) {
            @Override
            protected void escreverESincronizar(Path temporario, byte[] dados) throws IOException {
                if (falhar.get()) {
                    super.escreverESincronizar(temporario, "parcial-corrompido".getBytes(StandardCharsets.UTF_8));
                    throw new IOException("disco cheio simulado");
                }
                super.escreverESincronizar(temporario, dados);
            }
        };

        repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P1", "Cabo HDMI", Quantidade.de(5)));
            tx.salvarSaldo(SaldoEstoque.vazio("P1"));
            return null;
        });
        String conteudoOriginal = Files.readString(arquivo, StandardCharsets.UTF_8);

        falhar.set(true);
        assertThrows(FalhaDePersistenciaException.class, () -> repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P2", "Placa de Vídeo", Quantidade.de(1)));
            tx.salvarSaldo(SaldoEstoque.vazio("P2"));
            return null;
        }));

        assertEquals(conteudoOriginal, Files.readString(arquivo, StandardCharsets.UTF_8));
        assertTrue(repo.buscarProduto("P2").isEmpty());
        assertEquals(List.of(arquivo), listarArquivos(tempDir));

        EstoqueEmArquivo aposReinicio = new EstoqueEmArquivo(arquivo);
        assertTrue(aposReinicio.buscarProduto("P1").isPresent());
        assertTrue(aposReinicio.buscarProduto("P2").isEmpty());
    }

    @Test
    @DisplayName("Falha ao substituir o arquivo preserva original intacto e limpa temporário")
    void falhaNaSubstituicaoPreservaArquivoOriginal() throws IOException {
        Path arquivo = tempDir.resolve("estoque.txt");
        AtomicBoolean falhar = new AtomicBoolean(false);

        EstoqueEmArquivo repo = new EstoqueEmArquivo(arquivo) {
            @Override
            protected void substituirArquivo(Path temporario, Path destino) throws IOException {
                if (falhar.get()) {
                    throw new IOException("falha simulada no rename");
                }
                super.substituirArquivo(temporario, destino);
            }
        };

        repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P1", "Fonte 650W", Quantidade.de(2)));
            return null;
        });
        String conteudoOriginal = Files.readString(arquivo, StandardCharsets.UTF_8);

        falhar.set(true);
        assertThrows(FalhaDePersistenciaException.class, () -> repo.emTransacao(tx -> {
            tx.salvarProduto(new Produto("P2", "Gabinete", Quantidade.de(1)));
            return null;
        }));

        assertEquals(conteudoOriginal, Files.readString(arquivo, StandardCharsets.UTF_8));
        assertTrue(repo.buscarProduto("P2").isEmpty());
        assertEquals(List.of(arquivo), listarArquivos(tempDir));
    }

    @Test
    @DisplayName("Caracteres especiais no nome e código sobrevivem à serialização")
    void caracteresEspeciaisPreservados() {
        Path arquivo = tempDir.resolve("estoque.txt");
        EstoqueEmArquivo antes = new EstoqueEmArquivo(arquivo);
        antes.emTransacao(tx -> {
            tx.salvarProduto(new Produto("A|B\\1", "Monitor 27\" | IPS\\LED ação", Quantidade.de(2)));
            tx.salvarSaldo(SaldoEstoque.vazio("A|B\\1"));
            return null;
        });

        EstoqueEmArquivo depois = new EstoqueEmArquivo(arquivo);
        Produto recuperado = depois.buscarProduto("A|B\\1").orElseThrow();
        assertEquals("Monitor 27\" | IPS\\LED ação", recuperado.nome());
    }

    @Test
    @DisplayName("Arquivo corrompido lança FalhaDePersistenciaException ao carregar")
    void arquivoCorrompidoLancaExcecao() throws IOException {
        Path arquivo = tempDir.resolve("corrompido.txt");
        Files.writeString(arquivo, "LIXO_CORROMPIDO\n", StandardCharsets.UTF_8);

        assertThrows(FalhaDePersistenciaException.class, () -> new EstoqueEmArquivo(arquivo));
    }

    private static List<Path> listarArquivos(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.toList();
        }
    }
}
