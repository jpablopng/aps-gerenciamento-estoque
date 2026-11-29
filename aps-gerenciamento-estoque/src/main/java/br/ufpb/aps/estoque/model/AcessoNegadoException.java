package br.ufpb.aps.estoque.model;

public class AcessoNegadoException extends RegraNegocioException {
    private static final long serialVersionUID = 1L;

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}