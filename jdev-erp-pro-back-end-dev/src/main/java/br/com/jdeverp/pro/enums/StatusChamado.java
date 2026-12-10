package br.com.jdeverp.pro.enums;

public enum StatusChamado {
	
	
    ABERTO("Aberto"),
    EM_ANALISE("Em Análise"),
    AGUARDANDO_CLIENTE("Aguardando Cliente"),
    EM_ATENDIMENTO("Em Atendimento"),
    EM_DESENVOLVIMENTO("Em Desenvolvimento"),
    EM_TESTES("Em Testes"),
    AGUARDANDO_HOMOLOGACAO("Aguardando Homologação"),
    RESOLVIDO("Resolvido"),
    FECHADO("Fechado"),
    CANCELADO("Cancelado");

    private final String descricao;

    StatusChamado(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /**
     * Próximos status permitidos a partir deste (matriz P19, decidida em 2026-12-09).
     * Status final não tem próximo.
     */
    public java.util.Set<StatusChamado> proximosPermitidos() {
        switch (this) {
            case ABERTO:
                return java.util.EnumSet.of(EM_ANALISE, EM_ATENDIMENTO, CANCELADO);
            case EM_ANALISE:
                return java.util.EnumSet.of(EM_ATENDIMENTO, EM_DESENVOLVIMENTO, AGUARDANDO_CLIENTE, CANCELADO);
            case EM_ATENDIMENTO:
                return java.util.EnumSet.of(AGUARDANDO_CLIENTE, EM_DESENVOLVIMENTO, RESOLVIDO, CANCELADO);
            case AGUARDANDO_CLIENTE:
                return java.util.EnumSet.of(EM_ATENDIMENTO, CANCELADO);
            case EM_DESENVOLVIMENTO:
                return java.util.EnumSet.of(EM_TESTES, CANCELADO);
            case EM_TESTES:
                return java.util.EnumSet.of(AGUARDANDO_HOMOLOGACAO, EM_DESENVOLVIMENTO);
            case AGUARDANDO_HOMOLOGACAO:
                return java.util.EnumSet.of(RESOLVIDO, EM_DESENVOLVIMENTO);
            case RESOLVIDO:
                return java.util.EnumSet.of(FECHADO, EM_ATENDIMENTO);
            default:
                return java.util.EnumSet.noneOf(StatusChamado.class);
        }
    }

    /** Mesmo status não é transição; qualquer outro precisa estar em proximosPermitidos(). */
    public boolean podeIrPara(StatusChamado destino) {
        return destino == this || proximosPermitidos().contains(destino);
    }

    @Override
    public String toString() {
        return descricao;
    }

}
