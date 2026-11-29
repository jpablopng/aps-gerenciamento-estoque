package br.ufpb.aps.estoque.model;

public class OperacaoJaConcluidaException extends RegraNegocioException {
    private static final long serialVersionUID = 1L;

    public OperacaoJaConcluidaException(String mensagem) {
        super(mensagem);
    }
}
