package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.memoria.EstoqueEmMemoria;
import br.ufpb.aps.estoque.service.EstoqueFacade;
import br.ufpb.aps.estoque.service.ReposicaoAteMinimo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class MenuConsoleTest {

    private EstoqueFacade estoque;

    @BeforeEach
    void preparar() {
        estoque = new EstoqueFacade(new EstoqueEmMemoria(), new ReposicaoAteMinimo());
    }

    /** Executa o menu com as linhas digitadas e devolve tudo o que foi impresso. */
    private String executar(String... linhas) {
        String texto = String.join("\n", linhas) + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream saida = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new MenuConsole(estoque, new ByteArrayInputStream(texto.getBytes(StandardCharsets.UTF_8)), saida)
                .executar();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Gerente cadastra produto, dá entrada e consulta o saldo pelo menu")
    void fluxoCompletoDoGerente() {
        String saida = executar("1", "", "1", "MON-24", "Monitor", "3", "2", "MON-24", "10", "7", "MON-24", "0");

        assertTrue(saida.contains("Produto MON-24 cadastrado."));
        assertTrue(saida.contains("Entrada registrada."));
        assertEquals(10, estoque.saldo("MON-24").fisico().valor());
        assertTrue(saida.contains("Saldo de MON-24: físico 10"));
        assertTrue(saida.contains("Encerrando o menu."));
    }

    @Test
    @DisplayName("Reservar, confirmar e cancelar reserva")
    void reservaConfirmacaoECancelamento() {
        estoque.cadastrarProduto(new Usuario("G", Perfil.GERENTE), "TEC-01", "Teclado", 1);
        estoque.darEntrada(new Usuario("G", Perfil.GERENTE), "TEC-01", 10);

        String saida = executar("2", "", "3", "TEC-01", "4", "3", "TEC-01", "2", "4", "1", "5", "2", "0");

        assertTrue(saida.contains("Reserva 1 criada."));
        assertTrue(saida.contains("Reserva 1 confirmada."));
        assertTrue(saida.contains("Reserva 2 cancelada."));
        assertEquals(6, estoque.saldo("TEC-01").fisico().valor());
        assertEquals(0, estoque.saldo("TEC-01").reservado().valor());
    }

    @Test
    @DisplayName("Saída direta reduz o físico")
    void saidaDireta() {
        estoque.cadastrarProduto(new Usuario("G", Perfil.GERENTE), "TEC-01", "Teclado", 1);
        estoque.darEntrada(new Usuario("G", Perfil.GERENTE), "TEC-01", 10);

        String saida = executar("2", "", "6", "TEC-01", "4", "0");

        assertTrue(saida.contains("Saída registrada."));
        assertEquals(6, estoque.saldo("TEC-01").fisico().valor());
    }

    @Test
    @DisplayName("Operador não pode cadastrar produto: mostra mensagem e continua no menu")
    void operadorSemPermissao() {
        String saida = executar("2", "Caixa", "1", "TEC-01", "Teclado", "2", "0");

        assertTrue(saida.contains("Não foi possível concluir:"));
        assertTrue(saida.contains("Encerrando o menu."));
    }

    @Test
    @DisplayName("Entradas inválidas não derrubam o programa")
    void entradasInvalidas() {
        String saida = executar("9", "2", "", "abc", "2", "TEC-01", "dez", "2", "TEC-01", "-5", "0");

        assertTrue(saida.contains("Opção inválida: \"9\""));
        assertTrue(saida.contains("Opção inválida: \"abc\""));
        assertTrue(saida.contains("\"dez\" não é um número inteiro válido."));
        assertTrue(saida.contains("o valor não pode ser negativo."));
        assertTrue(saida.contains("Encerrando o menu."));
    }

    @Test
    @DisplayName("Estoque insuficiente mostra a mensagem de negócio sem stack trace")
    void estoqueInsuficiente() {
        estoque.cadastrarProduto(new Usuario("G", Perfil.GERENTE), "TEC-01", "Teclado", 1);
        estoque.darEntrada(new Usuario("G", Perfil.GERENTE), "TEC-01", 2);

        String saida = executar("2", "", "6", "TEC-01", "5", "0");

        assertTrue(saida.contains("só há 2 disponível(is)"));
        assertFalse(saida.contains("Exception"));
    }

    @Test
    @DisplayName("Trocar usuário muda as permissões")
    void trocarUsuario() {
        String saida = executar("2", "", "8", "1", "", "1", "TEC-01", "Teclado", "2", "0");

        assertTrue(saida.contains("Produto TEC-01 cadastrado."));
    }

    @Test
    @DisplayName("Fim da entrada encerra o menu sem erro")
    void fimDaEntrada() {
        String saida = executar("1", "");

        assertTrue(saida.contains("Encerrando o menu."));
    }
}