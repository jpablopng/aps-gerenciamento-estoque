package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.RegraNegocioException;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.service.EstoqueFacade;

import javax.swing.JOptionPane;

/**
 * Menu do estoque com janelas (JOptionPane).
 *
 * Usa as mesmas operações do {@link EstoqueFacade}; só muda a forma de mostrar
 * as mensagens e de pedir os dados ao usuário.
 *
 * Cancelar ou fechar uma janela de pergunta desiste da operação e volta ao menu.
 * Cancelar ou fechar o menu principal encerra o programa.
 */
public class MenuConsole {

    private static final String TITULO = "Gerenciamento de Estoque";

    private static final String[] OPCOES_MENU = {
            "1. Cadastrar produto",
            "2. Dar entrada",
            "3. Reservar",
            "4. Confirmar reserva",
            "5. Cancelar reserva",
            "6. Dar saída",
            "7. Consultar saldo",
            "8. Trocar usuário",
            "0. Sair"
    };

    private final EstoqueFacade estoque;
    private Usuario usuario;

    public MenuConsole(EstoqueFacade estoque) {
        this.estoque = estoque;
    }

    /** Executa o menu em loop até o usuário escolher "Sair" ou fechar a janela do menu. */
    public void executar() {
        usuario = escolherUsuario();
        if (usuario == null) {
            return;
        }
        boolean continuar = true;
        while (continuar) {
            String opcao = mostrarMenu();
            continuar = opcao != null && tratarOpcao(opcao.substring(0, 1));
        }
    }

    /** @return a opção escolhida (ex.: "1. Cadastrar produto") */
    private String mostrarMenu() {
        Object escolha = JOptionPane.showInputDialog(
                null,
                "Usuário: " + usuario + "\n\nEscolha uma operação:",
                TITULO,
                JOptionPane.PLAIN_MESSAGE,
                null,
                OPCOES_MENU,
                OPCOES_MENU[0]);
        return (String) escolha;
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
                case "8" -> trocarUsuario();
                case "0" -> {
                    return false;
                }
                default -> erro("Opção inválida: \"" + opcao + "\".");
            }
        } catch (OperacaoCanceladaException e) {
            // o usuário desistiu no meio da operação: volta ao menu sem mensagem
        } catch (EntradaInvalidaException | RegraNegocioException | IllegalArgumentException e) {
            erro("Não foi possível concluir: " + e.getMessage());
        }
        return true;
    }

    private void cadastrarProduto() {
        String codigo = ler("Código do produto:");
        String nome = ler("Nome do produto:");
        int minimo = lerInteiro("Estoque mínimo:");
        estoque.cadastrarProduto(usuario, codigo, nome, minimo);
        info("Produto " + codigo + " cadastrado.");
    }

    private void darEntrada() {
        String codigo = ler("Código do produto:");
        int quantidade = lerInteiro("Quantidade de entrada:");
        estoque.darEntrada(usuario, codigo, quantidade);
        info("Entrada registrada.\nSaldo: " + estoque.saldo(codigo));
    }

    private void reservar() {
        String codigo = ler("Código do produto:");
        int quantidade = lerInteiro("Quantidade a reservar:");
        long reserva = estoque.reservar(usuario, codigo, quantidade);
        info("Reserva " + reserva + " criada.\nSaldo: " + estoque.saldo(codigo));
    }

    private void confirmarReserva() {
        long id = lerLong("Número da reserva:");
        estoque.confirmarReserva(usuario, id);
        info("Reserva " + id + " confirmada.");
    }

    private void cancelarReserva() {
        long id = lerLong("Número da reserva:");
        estoque.cancelarReserva(usuario, id);
        info("Reserva " + id + " cancelada.");
    }

    private void darSaida() {
        String codigo = ler("Código do produto:");
        int quantidade = lerInteiro("Quantidade de saída:");
        estoque.darSaida(usuario, codigo, quantidade);
        info("Saída registrada.\nSaldo: " + estoque.saldo(codigo));
    }

    private void consultarSaldo() {
        String codigo = ler("Código do produto:");
        info("Saldo de " + codigo + ": " + estoque.saldo(codigo));
    }

    private void trocarUsuario() {
        Usuario novo = escolherUsuario();
        if (novo != null) {
            usuario = novo;
        }
    }

    /** @return o usuário escolhido, ou {@code null} se o usuário fechou alguma das janelas. */
    private Usuario escolherUsuario() {
        Perfil[] perfis = {Perfil.GERENTE, Perfil.OPERADOR};
        Object[] botoes = {Perfil.GERENTE.rotulo(), Perfil.OPERADOR.rotulo()};

        int escolha = JOptionPane.showOptionDialog(
                null,
                "Quem está operando o sistema?",
                TITULO,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                botoes,
                botoes[0]);
        if (escolha < 0) {
            return null;
        }

        Perfil perfil = perfis[escolha];
        String nome = JOptionPane.showInputDialog(
                null,
                "Nome (deixe em branco para \"" + perfil.rotulo() + "\"):",
                TITULO,
                JOptionPane.QUESTION_MESSAGE);
        if (nome == null) {
            return null;
        }
        return new Usuario(nome.isBlank() ? perfil.rotulo() : nome, perfil);
    }

    // ---- entrada e saída de dados -------------------------------------------------------------

    private String ler(String pergunta) {
        String texto = JOptionPane.showInputDialog(null, pergunta, TITULO, JOptionPane.QUESTION_MESSAGE);
        if (texto == null) {
            throw new OperacaoCanceladaException();
        }
        return texto.trim();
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

    private void info(String mensagem) {
        JOptionPane.showMessageDialog(null, mensagem, TITULO, JOptionPane.INFORMATION_MESSAGE);
    }

    private void erro(String mensagem) {
        JOptionPane.showMessageDialog(null, mensagem, TITULO, JOptionPane.ERROR_MESSAGE);
    }

    /** Dado digitado que não pôde ser interpretado (texto no lugar de número, por exemplo). */
    private static class EntradaInvalidaException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        EntradaInvalidaException(String mensagem) {
            super(mensagem);
        }
    }

    /** O usuário clicou em Cancelar ou fechou uma janela de pergunta. */
    private static class OperacaoCanceladaException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
