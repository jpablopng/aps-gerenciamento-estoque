package br.ufpb.aps.estoque.service;

import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.SaldoEstoque;

public interface PoliticaReposicao {
    Quantidade sugerirReposicao(Produto produto, SaldoEstoque saldo);

    String descricao();
}
