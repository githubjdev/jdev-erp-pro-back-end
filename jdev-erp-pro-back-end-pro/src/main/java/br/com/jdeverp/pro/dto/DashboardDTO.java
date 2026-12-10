package br.com.jdeverp.pro.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/* Resumo do painel. Vendas e produtos seguem o período; chamados abertos é o estado atual. */
@Getter
@Setter
public class DashboardDTO {

	private LocalDate periodoInicio;
	private LocalDate periodoFim;
	private long totalVendas;
	private BigDecimal faturamento = BigDecimal.ZERO;
	private long clientesAtivos;
	private long chamadosAbertos;
	private List<ProdutoVendidoDTO> produtosMaisVendidos;

	@Getter
	@Setter
	public static class ProdutoVendidoDTO {
		private Long produtoId;
		private String produtoNome;
		private Double quantidade;
		private BigDecimal total;
	}
}
