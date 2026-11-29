package br.ufpb.aps.estoque.service;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.EstoqueRepository;

import java.util.List;

public class EstoqueFacade {

    private final EstoqueService servico;

    public EstoqueFacade(EstoqueRepository repositorio, PoliticaReposicao politica,
                         AlertaEstoqueListener... ouvintes) {
        this.servico = new EstoqueService(repositorio, politica);
        for (AlertaEstoqueListener ouvinte : ouvintes) {
            servico.adicionarOuvinte(ouvinte);
        }
    }

    public void cadastrarProduto(Usuario usuario, String codigo, String nome, int estoqueMinimo) {
        servico.cadastrarProduto(usuario, codigo, nome, estoqueMinimo);
    }

    public void darEntrada(Usuario usuario, String codigo, int quantidade) {
        servico.registrarEntrada(usuario, codigo, quantidade);
    }

    public long reservar(Usuario usuario, String codigo, int quantidade) {
        Reserva reserva = servico.reservar(usuario, codigo, quantidade);
        return reserva.id();
    }

    public void confirmarReserva(Usuario usuario, long reservaId) {
        servico.confirmarReserva(usuario, reservaId);
    }

    public void cancelarReserva(Usuario usuario, long reservaId) {
        servico.cancelarReserva(usuario, reservaId);
    }

    public void darSaida(Usuario usuario, String codigo, int quantidade) {
        servico.registrarSaida(usuario, codigo, quantidade);
    }

    public void trocarPoliticaReposicao(Usuario usuario, PoliticaReposicao nova) {
        servico.trocarPoliticaReposicao(usuario, nova);
    }

    public SaldoEstoque saldo(String codigo) {
        return servico.saldo(codigo);
    }

    public List<Movimentacao> historico(String codigo) {
        return servico.movimentacoes(codigo);
    }
}
