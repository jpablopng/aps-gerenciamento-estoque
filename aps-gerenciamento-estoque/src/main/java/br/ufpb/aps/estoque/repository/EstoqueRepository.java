package br.ufpb.aps.estoque.repository;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public interface EstoqueRepository {
    Optional<Produto> buscarProduto(String codigo);

    Optional<SaldoEstoque> buscarSaldo(String codigo);

    Optional<Reserva> buscarReserva(long id);

    List<Movimentacao> movimentacoesDo(String codigo);

    // Grava tudo ou nada: se o trabalho lançar exceção, nada é salvo.
    <T> T emTransacao(Function<Transacao, T> trabalho);
}
