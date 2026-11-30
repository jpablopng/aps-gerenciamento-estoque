package br.ufpb.aps.estoque.service;

import br.ufpb.aps.estoque.model.AcessoNegadoException;
import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.memoria.EstoqueEmMemoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EstoqueFacadeTest {

    private static final String P = "MON-24";

    private final Usuario operador = new Usuario("Carlos", Perfil.OPERADOR);
    private final Usuario gerente = new Usuario("Ana", Perfil.GERENTE);
    private final List<AlertaEstoque> alertas = new ArrayList<>();

    private EstoqueFacade estoque;

    @BeforeEach
    void preparar() {
        estoque = new EstoqueFacade(new EstoqueEmMemoria(), new ReposicaoAteNivelAlvo(2), alertas::add);
        estoque.cadastrarProduto(gerente, P, "Monitor", 3);
    }

    @Test
    @DisplayName("Fluxo completo pela fachada atualiza saldo e histórico")
    void fluxoCompleto() {
        estoque.darEntrada(operador, P, 10);
        long reserva = estoque.reservar(operador, P, 4);
        estoque.confirmarReserva(operador, reserva);
        estoque.darSaida(operador, P, 1);

        SaldoEstoque saldo = estoque.saldo(P);
        assertEquals(5, saldo.fisico().valor());
        assertEquals(5, saldo.disponivel().valor());
        assertEquals(4, estoque.historico(P).size());
    }

    @Test
    @DisplayName("Ouvinte passado na fachada recebe o alerta de estoque mínimo")
    void avisaOuvinte() {
        estoque.darEntrada(operador, P, 5);
        estoque.darSaida(operador, P, 3);

        assertEquals(1, alertas.size());
    }

    @Test
    @DisplayName("Fachada mantém as permissões do serviço")
    void mantemPermissoes() {
        assertThrows(AcessoNegadoException.class,
                () -> estoque.cadastrarProduto(operador, "TEC-01", "Teclado", 2));
    }
}
