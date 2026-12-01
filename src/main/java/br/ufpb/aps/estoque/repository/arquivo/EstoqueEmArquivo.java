package br.ufpb.aps.estoque.repository.arquivo;

import br.ufpb.aps.estoque.model.Movimentacao;
import br.ufpb.aps.estoque.model.Produto;
import br.ufpb.aps.estoque.model.Reserva;
import br.ufpb.aps.estoque.model.SaldoEstoque;
import br.ufpb.aps.estoque.repository.EstoqueRepository;
import br.ufpb.aps.estoque.repository.FalhaDePersistenciaException;
import br.ufpb.aps.estoque.repository.Transacao;
import br.ufpb.aps.estoque.repository.arquivo.FormatoArquivoEstoque.EstadoEstoque;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Repositório persistido em arquivo com gravação protegida:
 * grava o estado completo num arquivo temporário no mesmo diretório, força a escrita em disco
 * e só então substitui o arquivo original.
 */
public class EstoqueEmArquivo implements EstoqueRepository {

    private final Path arquivo;
    private final Map<String, Produto> produtos = new HashMap<>();
    private final Map<String, SaldoEstoque> saldos = new HashMap<>();
    private final Map<Long, Reserva> reservas = new HashMap<>();
    private final List<Movimentacao> movimentacoes = new ArrayList<>();
    private long ultimoIdReserva;
    private long ultimoIdMovimentacao;

    public EstoqueEmArquivo(Path arquivo) {
        this.arquivo = Objects.requireNonNull(arquivo, "arquivo").toAbsolutePath().normalize();
        carregarSeExistir();
    }

    public Path arquivo() {
        return arquivo;
    }

    @Override
    public synchronized Optional<Produto> buscarProduto(String codigo) {
        return Optional.ofNullable(produtos.get(codigo));
    }

    @Override
    public synchronized Optional<SaldoEstoque> buscarSaldo(String codigo) {
        return Optional.ofNullable(saldos.get(codigo));
    }

    @Override
    public synchronized Optional<Reserva> buscarReserva(long id) {
        return Optional.ofNullable(reservas.get(id));
    }

    @Override
    public synchronized List<Movimentacao> movimentacoesDo(String codigo) {
        return movimentacoes.stream()
                .filter(m -> m.produtoCodigo().equals(codigo))
                .toList();
    }

    @Override
    public synchronized <T> T emTransacao(Function<Transacao, T> trabalho) {
        Rascunho rascunho = new Rascunho();
        T resultado = trabalho.apply(rascunho);
        EstadoEstoque proximoEstado = rascunho.gerarSnapshot();
        gravarProtegido(FormatoArquivoEstoque.serializar(proximoEstado));
        rascunho.confirmar();
        return resultado;
    }

    private void carregarSeExistir() {
        if (!Files.exists(arquivo)) {
            return;
        }
        try {
            String conteudo = Files.readString(arquivo, StandardCharsets.UTF_8);
            EstadoEstoque estado = FormatoArquivoEstoque.desserializar(conteudo);
            produtos.putAll(estado.produtos());
            saldos.putAll(estado.saldos());
            reservas.putAll(estado.reservas());
            movimentacoes.addAll(estado.movimentacoes());
            ultimoIdReserva = estado.ultimoIdReserva();
            ultimoIdMovimentacao = estado.ultimoIdMovimentacao();
        } catch (IOException e) {
            throw new FalhaDePersistenciaException("Falha ao ler arquivo de estoque: " + arquivo, e);
        }
    }

    private void gravarProtegido(String conteudo) {
        byte[] dados = conteudo.getBytes(StandardCharsets.UTF_8);
        Path diretorio = arquivo.getParent();
        Path temporario = null;
        try {
            if (diretorio != null) {
                Files.createDirectories(diretorio);
            }
            temporario = Files.createTempFile(diretorio, arquivo.getFileName().toString() + ".", ".tmp");
            escreverESincronizar(temporario, dados);
            substituirArquivo(temporario, arquivo);
        } catch (IOException e) {
            throw apagarTemporario(new FalhaDePersistenciaException("Falha ao gravar arquivo de estoque: " + arquivo, e),
                    temporario);
        } catch (RuntimeException e) {
            throw apagarTemporario(e, temporario);
        }
    }

    private static <E extends RuntimeException> E apagarTemporario(E falha, Path temporario) {
        if (temporario != null) {
            try {
                Files.deleteIfExists(temporario);
            } catch (IOException erroAoApagar) {
                falha.addSuppressed(erroAoApagar);
            }
        }
        return falha;
    }

    protected void escreverESincronizar(Path temporario, byte[] dados) throws IOException {
        try (FileChannel canal = FileChannel.open(
                temporario, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buffer = ByteBuffer.wrap(dados);
            while (buffer.hasRemaining()) {
                canal.write(buffer);
            }
            canal.force(true);
        }
    }

    protected void substituirArquivo(Path temporario, Path destino) throws IOException {
        try {
            Files.move(temporario, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporario, destino, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private final class Rascunho implements Transacao {

        private final Map<String, Produto> novosProdutos = new HashMap<>();
        private final Map<String, SaldoEstoque> novosSaldos = new HashMap<>();
        private final Map<Long, Reserva> novasReservas = new HashMap<>();
        private final List<Movimentacao> novasMovimentacoes = new ArrayList<>();
        private long idReserva = ultimoIdReserva;
        private long idMovimentacao = ultimoIdMovimentacao;

        @Override
        public Optional<Produto> buscarProduto(String codigo) {
            return Optional.ofNullable(novosProdutos.getOrDefault(codigo, produtos.get(codigo)));
        }

        @Override
        public Optional<SaldoEstoque> buscarSaldo(String codigo) {
            return Optional.ofNullable(novosSaldos.getOrDefault(codigo, saldos.get(codigo)));
        }

        @Override
        public Optional<Reserva> buscarReserva(long id) {
            return Optional.ofNullable(novasReservas.getOrDefault(id, reservas.get(id)));
        }

        @Override
        public void salvarProduto(Produto produto) {
            novosProdutos.put(produto.codigo(), produto);
        }

        @Override
        public void salvarSaldo(SaldoEstoque saldo) {
            novosSaldos.put(saldo.produtoCodigo(), saldo);
        }

        @Override
        public long proximoIdReserva() {
            return ++idReserva;
        }

        @Override
        public void salvarReserva(Reserva reserva) {
            novasReservas.put(reserva.id(), reserva);
        }

        @Override
        public long proximoIdMovimentacao() {
            return ++idMovimentacao;
        }

        @Override
        public void registrarMovimentacao(Movimentacao movimentacao) {
            novasMovimentacoes.add(movimentacao);
        }

        private EstadoEstoque gerarSnapshot() {
            Map<String, Produto> todosProdutos = new HashMap<>(produtos);
            todosProdutos.putAll(novosProdutos);

            Map<String, SaldoEstoque> todosSaldos = new HashMap<>(saldos);
            todosSaldos.putAll(novosSaldos);

            Map<Long, Reserva> todasReservas = new HashMap<>(reservas);
            todasReservas.putAll(novasReservas);

            List<Movimentacao> todasMovimentacoes = new ArrayList<>(movimentacoes.size() + novasMovimentacoes.size());
            todasMovimentacoes.addAll(movimentacoes);
            todasMovimentacoes.addAll(novasMovimentacoes);

            return new EstadoEstoque(
                    todosProdutos, todosSaldos, todasReservas, todasMovimentacoes, idReserva, idMovimentacao);
        }

        private void confirmar() {
            produtos.putAll(novosProdutos);
            saldos.putAll(novosSaldos);
            reservas.putAll(novasReservas);
            movimentacoes.addAll(novasMovimentacoes);
            ultimoIdReserva = idReserva;
            ultimoIdMovimentacao = idMovimentacao;
        }
    }
}
