package br.ufpb.aps.estoque.repository.arquivo;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.StatusReserva;
import br.ufpb.aps.estoque.repository.FalhaDePersistenciaException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DadosDemonstracaoTest {

    private static final Path DADOS_DEMO = Path.of("dados", "demo", "estoque.txt");
    private static final List<String> PRODUTOS_DEMO =
            List.of("TEC-MEC", "MOU-SF", "HDS-USB", "CAB-HDMI", "SSD-480", "FIG-DRG", "CRD-BST");

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Os dados de dados/demo carregam e cada saldo bate com o histórico e as reservas")
    void dadosDemoConsistentes() {
        EstoqueEmArquivo repositorio = new EstoqueEmArquivo(DADOS_DEMO);

        Map<String, Integer> reservadoAtivo = new HashMap<>();
        for (long id = 1; repositorio.buscarReserva(id).isPresent(); id++) {
            Reserva r = repositorio.buscarReserva(id).orElseThrow();
            if (r.status() == StatusReserva.ATIVA) {
                reservadoAtivo.merge(r.produtoCodigo(), r.quantidade().valor(), Integer::sum);
            }
        }

        for (String codigo : PRODUTOS_DEMO) {
            assertTrue(repositorio.buscarProduto(codigo).isPresent(), codigo);
            SaldoEstoque saldo = repositorio.buscarSaldo(codigo).orElseThrow();
            List<Movimentacao> historico = repositorio.movimentacoesDo(codigo);
            Movimentacao ultima = historico.get(historico.size() - 1);

            assertEquals(saldo.fisico(), ultima.fisicoApos(), codigo);
            assertEquals(saldo.disponivel(), ultima.disponivelApos(), codigo);
            assertEquals(Quantidade.de(reservadoAtivo.getOrDefault(codigo, 0)), saldo.reservado(), codigo);
        }
        assertTrue(repositorio.buscarProduto("MON-24").isEmpty(),
                "MON-24 fica de fora para o roteiro da demonstração rodar na primeira execução");
    }

    @Test
    @DisplayName("Primeira execução copia os dados de demonstração; depois não sobrescreve")
    void preparaSoQuandoVazio() throws IOException {
        Path execucao = tempDir.resolve("runtime").resolve("estoque.txt");

        assertTrue(DadosDemonstracao.prepararSeVazio(DADOS_DEMO, execucao));
        assertEquals(Files.readString(DADOS_DEMO), Files.readString(execucao));

        Files.writeString(execucao, "alterado");
        assertFalse(DadosDemonstracao.prepararSeVazio(DADOS_DEMO, execucao));
        assertEquals("alterado", Files.readString(execucao));
    }

    @Test
    @DisplayName("Sem dados de demonstração, o programa começa vazio")
    void semDadosDemo() {
        Path execucao = tempDir.resolve("runtime").resolve("estoque.txt");

        assertFalse(DadosDemonstracao.prepararSeVazio(tempDir.resolve("nao-existe.txt"), execucao));
        assertFalse(Files.exists(execucao));
    }

    @Test
    @DisplayName("Resetar apaga o que foi gerado e volta aos dados de demonstração")
    void resetar() throws IOException {
        Path pasta = tempDir.resolve("runtime");
        Path execucao = pasta.resolve("estoque.txt");
        Files.createDirectories(pasta);
        Files.writeString(execucao, "estoque alterado durante o uso");
        Files.writeString(pasta.resolve("alertas.log"), "alerta antigo");

        DadosDemonstracao.resetar(DADOS_DEMO, pasta, execucao);

        assertEquals(Files.readString(DADOS_DEMO), Files.readString(execucao));
        assertFalse(Files.exists(pasta.resolve("alertas.log")));
    }

    @Test
    @DisplayName("Resetar sem dados de demonstração é recusado e não apaga nada")
    void resetarSemDadosDemo() throws IOException {
        Path pasta = tempDir.resolve("runtime");
        Path execucao = pasta.resolve("estoque.txt");
        Files.createDirectories(pasta);
        Files.writeString(execucao, "dados atuais");

        assertThrows(FalhaDePersistenciaException.class,
                () -> DadosDemonstracao.resetar(tempDir.resolve("nao-existe.txt"), pasta, execucao));

        assertEquals("dados atuais", Files.readString(execucao));
    }
}
