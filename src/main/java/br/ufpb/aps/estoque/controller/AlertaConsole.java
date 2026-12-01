package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.service.AlertaEstoque;
import br.ufpb.aps.estoque.service.AlertaEstoqueListener;

import javax.swing.JOptionPane;

/** Mostra numa janela os alertas de estoque mínimo (Observer). */
public class AlertaConsole implements AlertaEstoqueListener {

    @Override
    public void estoqueMinimoAtingido(AlertaEstoque alerta) {
        String mensagem = String.format(
                "%s chegou ao estoque mínimo.%n%n"
                        + "Disponível: %s%n"
                        + "Mínimo: %s%n"
                        + "Sugestão (%s): comprar %s.",
                alerta.produto(), alerta.saldo().disponivel(), alerta.produto().estoqueMinimo(),
                alerta.criterio(), alerta.reposicaoSugerida());
        JOptionPane.showMessageDialog(null, mensagem, "Alerta de estoque", JOptionPane.WARNING_MESSAGE);
    }
}
