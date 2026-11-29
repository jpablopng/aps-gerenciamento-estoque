package br.ufpb.aps.estoque.model;

public enum StatusReserva {
    ATIVA("ativa"),
    CONFIRMADA("confirmada"),
    CANCELADA("cancelada");

    private final String descricao;

    StatusReserva(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
