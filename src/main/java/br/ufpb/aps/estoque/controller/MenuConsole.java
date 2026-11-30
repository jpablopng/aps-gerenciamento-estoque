package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.service.EstoqueFacade;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;


public class MenuConsole {

    private final EstoqueFacade estoque;
    private final BufferedReader entrada;
    private final PrintStream saida;

    public MenuConsole(EstoqueFacade estoque, InputStream entrada, PrintStream saida) {
        this.estoque = estoque;
        this.entrada = new BufferedReader(new InputStreamReader(entrada, StandardCharsets.UTF_8));
        this.saida = saida;
    }

    /** Executa o menu em loop até o usuário escolher "Sair" ou a entrada acabar. */
    public void executar() {
        try {
            boolean continuar = true;
            while (continuar) {
                mostrarMenu();
                continuar = tratarOpcao(ler("Opção: "));
            }
        } catch (EntradaEncerradaException e) {
            saida.println();
        }
        saida.println("Encerrando o menu.");
    }

    private void mostrarMenu() {
        saida.println();
        saida.println("=== Menu de Estoque ===");
        saida.println("0. Sair");
    }

    /** @return {@code false} quando o usuário pediu para sair. */
    private boolean tratarOpcao(String opcao) {
        switch (opcao) {
            case "0" -> {
                return false;
            }
            default -> saida.println("Opção inválida: \"" + opcao + "\". Escolha um número de 0 a 8.");
        }
        return true;
    }

    private String ler(String pergunta) {
        saida.print(pergunta);
        saida.flush();
        try {
            String linha = entrada.readLine();
            if (linha == null) {
                throw new EntradaEncerradaException();
            }
            return linha.trim();
        } catch (IOException e) {
            throw new EntradaEncerradaException();
        }
    }

    /** A entrada acabou (Ctrl+D / fim do arquivo): o menu deve encerrar sem erro. */
    private static class EntradaEncerradaException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}