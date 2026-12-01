package br.ufpb.aps.estoque;

import br.ufpb.aps.estoque.controller.AlertaConsole;
import br.ufpb.aps.estoque.controller.AlertaLogAdapter;
import br.ufpb.aps.estoque.controller.DemonstracaoEstoque;
import br.ufpb.aps.estoque.controller.MenuConsole;
import br.ufpb.aps.estoque.repository.arquivo.DadosDemonstracao;
import br.ufpb.aps.estoque.repository.arquivo.EstoqueEmArquivo;
import br.ufpb.aps.estoque.service.EstoqueFacade;
import br.ufpb.aps.estoque.service.ReposicaoAteNivelAlvo;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Ponto de entrada da aplicação.
 *
 * Regra do projeto: o Main só cria e conecta os componentes
 * (repositórios, serviços e controllers). Nenhuma regra de negócio fica aqui.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        System.out.println("Gerenciamento de Estoque | APS 2026.2 | Grupo 01");

        Path dadosDemo = Path.of("dados", "demo", "estoque.txt");
        Path pastaDados = Path.of("dados", "runtime");
        Path arquivoEstoque = pastaDados.resolve("estoque.txt");

        if (Arrays.asList(args).contains("--resetar")) {
            DadosDemonstracao.resetar(dadosDemo, pastaDados, arquivoEstoque);
            System.out.println("Dados resetados: dados/runtime foi apagada e os dados fictícios de dados/demo foram restaurados.");
        } else if (DadosDemonstracao.prepararSeVazio(dadosDemo, arquivoEstoque)) {
            System.out.println("Primeira execução: dados fictícios copiados de dados/demo para dados/runtime.");
        }

        Files.createDirectories(pastaDados);
        EstoqueFacade estoque = new EstoqueFacade(new EstoqueEmArquivo(arquivoEstoque),
                new ReposicaoAteNivelAlvo(2),
                new AlertaConsole(),
                new AlertaLogAdapter(loggerDeAlertas(pastaDados.resolve("alertas.log"))));

        if (Arrays.asList(args).contains("--demo")) {
            new DemonstracaoEstoque(estoque, System.out).executar();
        } else {
            SwingUtilities.invokeLater(() -> new MenuConsole(estoque).executar());
        }
    }

    private static Logger loggerDeAlertas(Path arquivo) throws IOException {
        Logger logger = Logger.getLogger("estoque.alertas");
        logger.setUseParentHandlers(false);
        FileHandler handler = new FileHandler(arquivo.toString(), true);
        handler.setFormatter(new SimpleFormatter());
        logger.addHandler(handler);
        return logger;
    }
}
