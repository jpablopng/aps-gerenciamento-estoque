package br.ufpb.aps.estoque.controller;

import br.ufpb.aps.estoque.model.Perfil;
import br.ufpb.aps.estoque.model.Usuario;
import br.ufpb.aps.estoque.repository.memoria.EstoqueEmMemoria;
import br.ufpb.aps.estoque.service.EstoqueFacade;
import br.ufpb.aps.estoque.service.ReposicaoPorLoteFixo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class AlertaLogAdapterTest {

    private final Usuario gerente = new Usuario("Ana", Perfil.GERENTE);
    private final List<LogRecord> registros = new ArrayList<>();

    private EstoqueFacade estoque;

    @BeforeEach
    void preparar() {
        Logger logger = Logger.getLogger("teste.alertas." + System.nanoTime());
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord registro) {
                registros.add(registro);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        estoque = new EstoqueFacade(new EstoqueEmMemoria(), new ReposicaoPorLoteFixo(12),
                new AlertaLogAdapter(logger));
        estoque.cadastrarProduto(gerente, "MON-24", "Monitor", 3);
    }

    @Test
    @DisplayName("Alerta de estoque mínimo vira um aviso no log")
    void alertaViraAviso() {
        estoque.darEntrada(gerente, "MON-24", 5);
        estoque.darSaida(gerente, "MON-24", 3);

        assertEquals(1, registros.size());
        LogRecord registro = registros.get(0);
        assertEquals(Level.WARNING, registro.getLevel());
        String texto = MessageFormat.format(registro.getMessage(), registro.getParameters());
        assertEquals("Estoque mínimo: MON-24 | disponível 2 | mínimo 3 | comprar 12 (comprar em lotes de 12)", texto);
    }

    @Test
    @DisplayName("Sem chegar ao mínimo, nada é registrado no log")
    void semAlertaSemLog() {
        estoque.darEntrada(gerente, "MON-24", 10);

        assertTrue(registros.isEmpty());
    }
}
