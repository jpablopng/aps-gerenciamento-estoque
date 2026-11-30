package br.ufpb.aps.estoque.repository.arquivo;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Quantidade;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.model.StatusReserva;
import br.ufpb.aps.estoque.model.TipoMovimentacao;
import br.ufpb.aps.estoque.repository.FalhaDePersistenciaException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Serialização e desserialização do snapshot completo do estoque em texto UTF-8.
 *
 * Formato (versão 1):
 * - Cabeçalho: VERSAO=1, ULTIMO_ID_RESERVA=<n>, ULTIMO_ID_MOVIMENTACAO=<n>
 * - Registros separados por '|' com escape de '\\', '|', '\n' e '\r'.
 */
final class FormatoArquivoEstoque {

    private static final String VERSAO_ATUAL = "1";

    private FormatoArquivoEstoque() {
    }

    record EstadoEstoque(
            Map<String, Produto> produtos,
            Map<String, SaldoEstoque> saldos,
            Map<Long, Reserva> reservas,
            List<Movimentacao> movimentacoes,
            long ultimoIdReserva,
            long ultimoIdMovimentacao) {
    }

    static String serializar(EstadoEstoque estado) {
        StringBuilder sb = new StringBuilder();
        sb.append("VERSAO=").append(VERSAO_ATUAL).append('\n');
        sb.append("ULTIMO_ID_RESERVA=").append(estado.ultimoIdReserva()).append('\n');
        sb.append("ULTIMO_ID_MOVIMENTACAO=").append(estado.ultimoIdMovimentacao()).append('\n');

        estado.produtos().values().stream()
                .sorted(Comparator.comparing(Produto::codigo))
                .forEach(p -> sb.append("PRODUTO|")
                        .append(escapar(p.codigo())).append('|')
                        .append(escapar(p.nome())).append('|')
                        .append(p.estoqueMinimo().valor()).append('\n'));

        estado.saldos().values().stream()
                .sorted(Comparator.comparing(SaldoEstoque::produtoCodigo))
                .forEach(s -> sb.append("SALDO|")
                        .append(escapar(s.produtoCodigo())).append('|')
                        .append(s.fisico().valor()).append('|')
                        .append(s.reservado().valor()).append('\n'));

        estado.reservas().values().stream()
                .sorted(Comparator.comparingLong(Reserva::id))
                .forEach(r -> sb.append("RESERVA|")
                        .append(r.id()).append('|')
                        .append(escapar(r.produtoCodigo())).append('|')
                        .append(r.quantidade().valor()).append('|')
                        .append(r.status().name()).append('|')
                        .append(r.criadaEm()).append('\n'));

        for (Movimentacao m : estado.movimentacoes()) {
            sb.append("MOVIMENTACAO|")
                    .append(m.id()).append('|')
                    .append(escapar(m.produtoCodigo())).append('|')
                    .append(m.tipo().name()).append('|')
                    .append(m.quantidade().valor()).append('|')
                    .append(m.reservaId() == null ? "" : m.reservaId()).append('|')
                    .append(m.dataHora()).append('|')
                    .append(m.fisicoApos().valor()).append('|')
                    .append(m.disponivelApos().valor()).append('\n');
        }

        return sb.toString();
    }

    static EstadoEstoque desserializar(String conteudo) {
        Map<String, Produto> produtos = new HashMap<>();
        Map<String, SaldoEstoque> saldos = new HashMap<>();
        Map<Long, Reserva> reservas = new HashMap<>();
        List<Movimentacao> movimentacoes = new ArrayList<>();
        String versao = null;
        Long ultimoIdReserva = null;
        Long ultimoIdMovimentacao = null;

        String[] linhas = conteudo.split("\\r?\\n");
        for (int i = 0; i < linhas.length; i++) {
            String linha = linhas[i];
            if (linha.isEmpty()) {
                continue;
            }
            int numeroLinha = i + 1;
            try {
                if (linha.startsWith("VERSAO=")) {
                    versao = linha.substring("VERSAO=".length());
                } else if (linha.startsWith("ULTIMO_ID_RESERVA=")) {
                    ultimoIdReserva = parseNaoNegativoLong(linha.substring("ULTIMO_ID_RESERVA=".length()));
                } else if (linha.startsWith("ULTIMO_ID_MOVIMENTACAO=")) {
                    ultimoIdMovimentacao = parseNaoNegativoLong(linha.substring("ULTIMO_ID_MOVIMENTACAO=".length()));
                } else {
                    List<String> campos = dividirCampos(linha);
                    String tipo = campos.get(0);
                    switch (tipo) {
                        case "PRODUTO" -> {
                            exigirQuantidadeCampos(campos, 4);
                            Produto produto = new Produto(
                                    campos.get(1),
                                    campos.get(2),
                                    Quantidade.de(Integer.parseInt(campos.get(3))));
                            produtos.put(produto.codigo(), produto);
                        }
                        case "SALDO" -> {
                            exigirQuantidadeCampos(campos, 4);
                            SaldoEstoque saldo = SaldoEstoque.de(
                                    campos.get(1),
                                    Quantidade.de(Integer.parseInt(campos.get(2))),
                                    Quantidade.de(Integer.parseInt(campos.get(3))));
                            saldos.put(saldo.produtoCodigo(), saldo);
                        }
                        case "RESERVA" -> {
                            exigirQuantidadeCampos(campos, 6);
                            Reserva reserva = Reserva.reconstituir(
                                    Long.parseLong(campos.get(1)),
                                    campos.get(2),
                                    Quantidade.de(Integer.parseInt(campos.get(3))),
                                    StatusReserva.valueOf(campos.get(4)),
                                    LocalDateTime.parse(campos.get(5)));
                            reservas.put(reserva.id(), reserva);
                        }
                        case "MOVIMENTACAO" -> {
                            exigirQuantidadeCampos(campos, 9);
                            Long reservaId = campos.get(5).isEmpty() ? null : Long.parseLong(campos.get(5));
                            Movimentacao mov = new Movimentacao(
                                    Long.parseLong(campos.get(1)),
                                    campos.get(2),
                                    TipoMovimentacao.valueOf(campos.get(3)),
                                    Quantidade.de(Integer.parseInt(campos.get(4))),
                                    reservaId,
                                    LocalDateTime.parse(campos.get(6)),
                                    Quantidade.de(Integer.parseInt(campos.get(7))),
                                    Quantidade.de(Integer.parseInt(campos.get(8))));
                            movimentacoes.add(mov);
                        }
                        default -> throw new FalhaDePersistenciaException(
                                "Registro desconhecido na linha " + numeroLinha + ": " + tipo);
                    }
                }
            } catch (FalhaDePersistenciaException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new FalhaDePersistenciaException(
                        "Arquivo de estoque corrompido na linha " + numeroLinha + ".", e);
            }
        }

        if (!VERSAO_ATUAL.equals(versao)) {
            throw new FalhaDePersistenciaException(
                    "Versão do arquivo de estoque inválida ou ausente: " + versao);
        }
        if (ultimoIdReserva == null || ultimoIdMovimentacao == null) {
            throw new FalhaDePersistenciaException(
                    "Cabeçalho incompleto no arquivo de estoque.");
        }

        return new EstadoEstoque(produtos, saldos, reservas, movimentacoes, ultimoIdReserva, ultimoIdMovimentacao);
    }

    private static long parseNaoNegativoLong(String valor) {
        long parsed = Long.parseLong(valor);
        if (parsed < 0) {
            throw new IllegalArgumentException("Identificador negativo: " + parsed);
        }
        return parsed;
    }

    private static void exigirQuantidadeCampos(List<String> campos, int esperado) {
        if (campos.size() != esperado) {
            throw new IllegalArgumentException("Esperados " + esperado + " campos, encontrados " + campos.size());
        }
    }

    private static String escapar(String texto) {
        StringBuilder sb = new StringBuilder(texto.length());
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '|' -> sb.append("\\|");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static List<String> dividirCampos(String linha) {
        List<String> campos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        for (int i = 0; i < linha.length(); i++) {
            char c = linha.charAt(i);
            if (c == '\\') {
                if (i + 1 >= linha.length()) {
                    throw new IllegalArgumentException("Escape incompleto no fim da linha.");
                }
                char proximo = linha.charAt(++i);
                switch (proximo) {
                    case '\\' -> atual.append('\\');
                    case '|' -> atual.append('|');
                    case 'n' -> atual.append('\n');
                    case 'r' -> atual.append('\r');
                    default -> throw new IllegalArgumentException("Sequência de escape inválida: \\" + proximo);
                }
            } else if (c == '|') {
                campos.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        campos.add(atual.toString());
        return campos;
    }
}
