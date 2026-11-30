package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.RegraNegocioException;
import br.ufpb.aps.estoque.model.Usuario;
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
    private Usuario usuario;

    public MenuConsole(EstoqueFacade estoque, InputStream entrada, PrintStream saida) {
        this.estoque = estoque;
        this.entrada = new BufferedReader(new InputStreamReader(entrada, StandardCharsets.UTF_8));
        this.saida = saida;
    }

    /** Executa o menu em loop até o usuário escolher "Sair" ou a entrada acabar. */
    public void executar() {
        try {
            usuario = escolherUsuario();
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
        saida.println("=== Menu de Estoque | Usuário: " + usuario + " ===");
        saida.println("1. Cadastrar produto");
        saida.println("2. Dar entrada");
        saida.println("3. Reservar");
        saida.println("4. Confirmar reserva");
        saida.println("5. Cancelar reserva");
        saida.println("6. Dar saída");
        saida.println("7. Consultar saldo");
        saida.println("8. Trocar usuário");
        saida.println("0. Sair");
    }

    /** @return {@code false} quando o usuário pediu para sair. */
    private boolean tratarOpcao(String opcao) {
        try {
            switch (opcao) {
                case "1" -> cadastrarProduto();
                case "2" -> darEntrada();
                case "3" -> reservar();
                case "4" -> confirmarReserva();
                case "5" -> cancelarReserva();
                case "6" -> darSaida();
                case "7" -> consultarSaldo();
                case "8" -> usuario = escolherUsuario();
                case "0" -> {
                    return false;
                }
                default -> saida.println("Opção inválida: \"" + opcao + "\". Escolha um número de 0 a 8.");
            }
        } catch (EntradaInvalidaException | RegraNegocioException | IllegalArgumentException e) {
            saida.println("Não foi possível concluir: " + e.getMessage());
        }
        return true;
    }

    private void cadastrarProduto() {
        String codigo = ler("Código do produto: ");
        String nome = ler("Nome do produto: ");
        int minimo = lerInteiro("Estoque mínimo: ");
        estoque.cadastrarProduto(usuario, codigo, nome, minimo);
        saida.println("Produto " + codigo + " cadastrado.");
    }

    private void darEntrada() {
        String codigo = ler("Código do produto: ");
        int quantidade = lerInteiro("Quantidade de entrada: ");
        estoque.darEntrada(usuario, codigo, quantidade);
        saida.println("Entrada registrada. Saldo: " + estoque.saldo(codigo));
    }

    private void reservar() {
        String codigo = ler("Código do produto: ");
        int quantidade = lerInteiro("Quantidade a reservar: ");
        long reserva = estoque.reservar(usuario, codigo, quantidade);
        saida.println("Reserva " + reserva + " criada. Saldo: " + estoque.saldo(codigo));
    }

    private void confirmarReserva() {
        long id = lerLong("Número da reserva: ");
        estoque.confirmarReserva(usuario, id);
        saida.println("Reserva " + id + " confirmada.");
    }

    private void cancelarReserva() {
        long id = lerLong("Número da reserva: ");
        estoque.cancelarReserva(usuario, id);
        saida.println("Reserva " + id + " cancelada.");
    }

    private void darSaida() {
        String codigo = ler("Código do produto: ");
        int quantidade = lerInteiro("Quantidade de saída: ");
        estoque.darSaida(usuario, codigo, quantidade);
        saida.println("Saída registrada. Saldo: " + estoque.saldo(codigo));
    }

    private void consultarSaldo() {
        String codigo = ler("Código do produto: ");
        saida.println("Saldo de " + codigo + ": " + estoque.saldo(codigo));
    }

    private Usuario escolherUsuario() {
        while (true) {
            saida.println();
            saida.println("Quem está operando o sistema?");
            saida.println("1. Gerente");
            saida.println("2. Operador");
            String opcao = ler("Perfil: ");
            Perfil perfil = switch (opcao) {
                case "1" -> Perfil.GERENTE;
                case "2" -> Perfil.OPERADOR;
                default -> null;
            };
            if (perfil == null) {
                saida.println("Opção inválida: \"" + opcao + "\". Digite 1 ou 2.");
                continue;
            }
            String nome = ler("Nome (Enter para \"" + perfil.rotulo() + "\"): ");
            return new Usuario(nome.isBlank() ? perfil.rotulo() : nome, perfil);
        }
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

    private int lerInteiro(String pergunta) {
        String texto = ler(pergunta);
        try {
            int valor = Integer.parseInt(texto);
            if (valor < 0) {
                throw new EntradaInvalidaException("o valor não pode ser negativo.");
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new EntradaInvalidaException("\"" + texto + "\" não é um número inteiro válido.");
        }
    }

    private long lerLong(String pergunta) {
        String texto = ler(pergunta);
        try {
            return Long.parseLong(texto);
        } catch (NumberFormatException e) {
            throw new EntradaInvalidaException("\"" + texto + "\" não é um número válido.");
        }
    }

    /** Dado digitado que não pôde ser interpretado (texto no lugar de número, por exemplo). */
    private static class EntradaInvalidaException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        EntradaInvalidaException(String mensagem) {
            super(mensagem);
        }
    }

    /** A entrada acabou (Ctrl+D / fim do arquivo): o menu deve encerrar sem erro. */
    private static class EntradaEncerradaException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
