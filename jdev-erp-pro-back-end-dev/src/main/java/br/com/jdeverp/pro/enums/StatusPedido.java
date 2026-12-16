package br.com.jdeverp.pro.enums;
public enum StatusPedido {

    AGUARDANDO_PAGAMENTO("Aguardando Pagamento"),
    PAGAMENTO_APROVADO("Pagamento Aprovado"),
    PAGAMENTO_RECUSADO("Pagamento Recusado"),
    EM_SEPARACAO("Em Separação"),
    SEPARADO("Separado"),
    FATURADO("Faturado"),
    AGUARDANDO_ENVIO("Aguardando Envio"),
    ENVIADO("Enviado"),
    EM_TRANSPORTE("Em Transporte"),
    ENTREGUE("Entregue"),
    CANCELADO("Cancelado"),
    DEVOLVIDO("Devolvido"),
    REEMBOLSADO("Reembolsado"),
    RECEBIDO("Recebido");

    private final String descricao;

    StatusPedido(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /*Status em que a venda conta como realizada: pagamento aprovado em diante (decisão de 2026-12-09).
     * Ficam de fora: AGUARDANDO_PAGAMENTO, PAGAMENTO_RECUSADO, CANCELADO, DEVOLVIDO e REEMBOLSADO.*/
    public static final java.util.List<StatusPedido> STATUS_DE_VENDA = java.util.List.of(
            PAGAMENTO_APROVADO, EM_SEPARACAO, SEPARADO, FATURADO, AGUARDANDO_ENVIO, ENVIADO, EM_TRANSPORTE, ENTREGUE);

    /*Estados em que itens, desconto, frete e taxas ainda podem ser alterados*/
    public boolean isEditavel() {
        return this == AGUARDANDO_PAGAMENTO || this == PAGAMENTO_RECUSADO;
    }

    /*Próximos status permitidos a partir deste, conforme o tipo do pedido (matriz de mercado, decidida em 2026-12-10).
     * Compra: pago vai para RECEBIDO (em partes, ver PedidoService.receberItens) ou CANCELADO; recebido vira DEVOLVIDO.
     * Venda e brinde: separação e faturamento antes da saída; cancelar até o envio devolve o estoque (P34);
     * retirada no balcão vai de FATURADO direto para ENTREGUE.
     * REEMBOLSADO vale para DEVOLVIDO e para CANCELADO; o service recusa reembolso de cancelado que nunca foi pago.*/
    public java.util.Set<StatusPedido> proximosPermitidos(TipoPedido tipo) {
        return tipo == TipoPedido.COMPRA ? proximosDaCompra() : proximosDaVenda();
    }

    private java.util.Set<StatusPedido> proximosDaVenda() {
        return switch (this) {
            case AGUARDANDO_PAGAMENTO -> java.util.EnumSet.of(PAGAMENTO_APROVADO, PAGAMENTO_RECUSADO, CANCELADO);
            case PAGAMENTO_RECUSADO -> java.util.EnumSet.of(AGUARDANDO_PAGAMENTO, CANCELADO);
            case PAGAMENTO_APROVADO -> java.util.EnumSet.of(EM_SEPARACAO, CANCELADO);
            case EM_SEPARACAO -> java.util.EnumSet.of(SEPARADO, CANCELADO);
            case SEPARADO -> java.util.EnumSet.of(FATURADO, CANCELADO);
            case FATURADO -> java.util.EnumSet.of(AGUARDANDO_ENVIO, ENTREGUE, CANCELADO);
            case AGUARDANDO_ENVIO -> java.util.EnumSet.of(ENVIADO, CANCELADO);
            case ENVIADO -> java.util.EnumSet.of(EM_TRANSPORTE, ENTREGUE);
            case EM_TRANSPORTE -> java.util.EnumSet.of(ENTREGUE, DEVOLVIDO);
            case ENTREGUE -> java.util.EnumSet.of(DEVOLVIDO);
            case DEVOLVIDO, CANCELADO -> java.util.EnumSet.of(REEMBOLSADO);
            case REEMBOLSADO, RECEBIDO -> java.util.EnumSet.noneOf(StatusPedido.class);
        };
    }

    private java.util.Set<StatusPedido> proximosDaCompra() {
        return switch (this) {
            case AGUARDANDO_PAGAMENTO -> java.util.EnumSet.of(PAGAMENTO_APROVADO, PAGAMENTO_RECUSADO, CANCELADO);
            case PAGAMENTO_RECUSADO -> java.util.EnumSet.of(AGUARDANDO_PAGAMENTO, CANCELADO);
            case PAGAMENTO_APROVADO -> java.util.EnumSet.of(RECEBIDO, CANCELADO);
            case RECEBIDO -> java.util.EnumSet.of(DEVOLVIDO);
            case DEVOLVIDO, CANCELADO -> java.util.EnumSet.of(REEMBOLSADO);
            case EM_SEPARACAO, SEPARADO, FATURADO, AGUARDANDO_ENVIO, ENVIADO, EM_TRANSPORTE, ENTREGUE, REEMBOLSADO ->
                    java.util.EnumSet.noneOf(StatusPedido.class);
        };
    }

    public boolean podeIrPara(StatusPedido novo, TipoPedido tipo) {
        return novo != null && proximosPermitidos(tipo).contains(novo);
    }
}
