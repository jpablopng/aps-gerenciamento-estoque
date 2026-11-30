package br.ufpb.aps.estoque.service;

import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.memoria.EstoqueEmMemoria;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReposicaoAteMinimoTest {

    private final Produto produto = new Produto("P1", "Teclado", Quantidade.de(3));
    private final PoliticaReposicao politica = new ReposicaoAteMinimo();

    private static SaldoEstoque disponivel(int valor) {
        return SaldoEstoque.de("P1", Quantidade.de(valor), Quantidade.ZERO);
    }

    @Test
    @DisplayName("Até o mínimo: compra só o que falta para passar do mínimo")
    void compraSoOQueFalta() {
        assertEquals(Quantidade.de(2), politica.sugerirReposicao(produto, disponivel(2)));
        assertEquals(Quantidade.de(4), politica.sugerirReposicao(produto, disponivel(0)));
    }

    @Test
    @DisplayName("Até o mínimo: na fronteira, um acima do mínimo, não sugere compra")
    void fronteira() {
        assertEquals(Quantidade.de(1), politica.sugerirReposicao(produto, disponivel(3)));
        assertEquals(Quantidade.ZERO, politica.sugerirReposicao(produto, disponivel(4)));
    }

    @Test
    @DisplayName("Nova política entra no sistema sem mudar o serviço")
    void trocaSemMudarOServico() {
        Usuario gerente = new Usuario("Ana", Perfil.GERENTE);
        List<AlertaEstoque> alertas = new ArrayList<>();
        EstoqueFacade estoque = new EstoqueFacade(new EstoqueEmMemoria(), new ReposicaoPorLoteFixo(12), alertas::add);
        estoque.cadastrarProduto(gerente, "P1", "Teclado", 3);
        estoque.darEntrada(gerente, "P1", 5);

        estoque.trocarPoliticaReposicao(gerente, politica);
        estoque.darSaida(gerente, "P1", 3);

        assertEquals(1, alertas.size());
        assertEquals(Quantidade.de(2), alertas.get(0).reposicaoSugerida());
        assertEquals(politica.descricao(), alertas.get(0).criterio());
    }
}
