package br.ufpb.aps.estoque;

import br.ufpb.aps.estoque.controller.AlertaConsole;
import br.ufpb.aps.estoque.controller.AlertaLogAdapter;
import br.ufpb.aps.estoque.controller.DemonstracaoEstoque;
import br.ufpb.aps.estoque.repository.arquivo.EstoqueEmArquivo;
import br.ufpb.aps.estoque.service.EstoqueFacade;
import br.ufpb.aps.estoque.service.ReposicaoAteNivelAlvo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

        Path pastaDados = Files.createDirectories(Path.of("dados", "runtime"));
        EstoqueFacade estoque = new EstoqueFacade(new EstoqueEmArquivo(pastaDados.resolve("estoque.txt")),
                new ReposicaoAteNivelAlvo(2),
                new AlertaConsole(System.out),
                new AlertaLogAdapter(loggerDeAlertas(pastaDados.resolve("alertas.log"))));

        new DemonstracaoEstoque(estoque, System.out).executar();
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
