package br.ufpb.aps.estoque.service;

import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.SaldoEstoque;

public final class ReposicaoAteMinimo implements PoliticaReposicao {

    @Override
    public Quantidade sugerirReposicao(Produto produto, SaldoEstoque saldo) {
        int minimo = produto.estoqueMinimo().valor();
        int disponivel = saldo.disponivel().valor();
        if (disponivel > minimo) {
            return Quantidade.ZERO;
        }
        return Quantidade.de(minimo - disponivel + 1);
    }

    @Override
    public String descricao() {
        return "repor só o que falta para passar do mínimo";
    }
}
