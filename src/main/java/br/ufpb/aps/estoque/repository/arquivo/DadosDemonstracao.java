package br.ufpb.aps.estoque.repository.arquivo;

import br.ufpb.aps.estoque.repository.FalhaDePersistenciaException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Dados fictícios de demonstração. O arquivo em {@code dados/demo} fica no repositório e o programa
 * nunca o altera: ele trabalha numa cópia em {@code dados/runtime}, que pode ser resetada a qualquer momento.
 */
public final class DadosDemonstracao {

    private DadosDemonstracao() {
    }

    /**
     * Copia os dados de demonstração para o arquivo de execução se ele ainda não existir.
     * Devolve {@code true} se copiou. Sem arquivo de demonstração, o programa começa vazio.
     */
    public static boolean prepararSeVazio(Path arquivoDemo, Path arquivoExecucao) {
        if (Files.exists(arquivoExecucao) || !Files.exists(arquivoDemo)) {
            return false;
        }
        copiar(arquivoDemo, arquivoExecucao);
        return true;
    }

    /**
     * Apaga tudo o que foi gerado na pasta de execução (estoque, log de alertas, temporários)
     * e volta aos dados de demonstração.
     */
    public static void resetar(Path arquivoDemo, Path pastaExecucao, Path arquivoExecucao) {
        Path demo = arquivoDemo.toAbsolutePath().normalize();
        Path pasta = pastaExecucao.toAbsolutePath().normalize();
        if (!Files.exists(demo)) {
            throw new FalhaDePersistenciaException("Dados de demonstração não encontrados: " + arquivoDemo);
        }
        if (demo.startsWith(pasta)) {
            throw new IllegalArgumentException("A pasta de execução não pode conter os dados de demonstração.");
        }
        apagarPasta(pasta);
        copiar(arquivoDemo, arquivoExecucao);
    }

    private static void apagarPasta(Path pasta) {
        if (!Files.exists(pasta)) {
            return;
        }
        try (Stream<Path> caminhos = Files.walk(pasta)) {
            List<Path> doMaisFundoParaORaiz = caminhos.sorted(Comparator.reverseOrder()).toList();
            for (Path caminho : doMaisFundoParaORaiz) {
                Files.delete(caminho);
            }
        } catch (IOException e) {
            throw new FalhaDePersistenciaException("Falha ao apagar a pasta de execução: " + pasta, e);
        }
    }

    private static void copiar(Path origem, Path destino) {
        try {
            Path pasta = destino.toAbsolutePath().getParent();
            if (pasta != null) {
                Files.createDirectories(pasta);
            }
            Files.copy(origem, destino);
        } catch (IOException e) {
            throw new FalhaDePersistenciaException(
                    "Falha ao copiar os dados de demonstração para " + destino, e);
        }
    }
}
