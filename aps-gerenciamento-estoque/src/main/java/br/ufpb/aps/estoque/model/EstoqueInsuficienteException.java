package br.ufpb.aps.estoque.model;

public class EstoqueInsuficienteException extends RegraNegocioException {
    private static final long serialVersionUID = 1L;

    public EstoqueInsuficienteException(String mensagem) {
        super(mensagem);
    }
}
