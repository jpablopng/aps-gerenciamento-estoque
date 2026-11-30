package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.service.AlertaEstoque;
import br.ufpb.aps.estoque.service.AlertaEstoqueListener;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AlertaLogAdapter implements AlertaEstoqueListener {

    private final Logger logger;

    public AlertaLogAdapter(Logger logger) {
        this.logger = Objects.requireNonNull(logger);
    }

    @Override
    public void estoqueMinimoAtingido(AlertaEstoque alerta) {
        logger.log(Level.WARNING, "Estoque mínimo: {0} | disponível {1} | mínimo {2} | comprar {3} ({4})",
                new Object[]{
                        alerta.produto().codigo(),
                        alerta.saldo().disponivel(),
                        alerta.produto().estoqueMinimo(),
                        alerta.reposicaoSugerida(),
                        alerta.criterio()
                });
    }
}
