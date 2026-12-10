package br.com.jdeverp.pro.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/* Histórico de compras de um cliente: só vendas realizadas (pagamento aprovado em diante). */
@Getter
@Setter
public class HistoricoComprasDTO {

	private Long clienteId;
	private long quantidadeCompras;
	private BigDecimal totalGasto = BigDecimal.ZERO;
	private LocalDate ultimaCompra;
	private List<PedidoDTO> compras;
}
