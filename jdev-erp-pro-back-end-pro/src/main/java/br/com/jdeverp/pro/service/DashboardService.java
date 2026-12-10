package br.com.jdeverp.pro.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.jdeverp.pro.dto.DashboardDTO;
import br.com.jdeverp.pro.dto.DashboardDTO.ProdutoVendidoDTO;
import br.com.jdeverp.pro.enums.StatusChamado;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.repository.ChamadoRepository;
import br.com.jdeverp.pro.repository.ItemPedidoRepository;
import br.com.jdeverp.pro.repository.PedidoRepository;

/*Painel: vendas realizadas (pagamento aprovado em diante), faturamento, clientes ativos,
 * produtos mais vendidos e chamados abertos.*/
@Service
@Transactional(readOnly = true)
public class DashboardService {

	/*Quantidade de produtos no ranking*/
	private static final int TOP_PRODUTOS = 10;

	/*Chamado finalizado: não entra em "abertos"*/
	private static final List<StatusChamado> CHAMADOS_FINALIZADOS =
			List.of(StatusChamado.RESOLVIDO, StatusChamado.FECHADO, StatusChamado.CANCELADO);

	@Autowired
	private PedidoRepository pedidoRepository;

	@Autowired
	private ItemPedidoRepository itemPedidoRepository;

	@Autowired
	private ChamadoRepository chamadoRepository;

	@Autowired
	private UsuarioLogadoService usuarioLogadoService;

	/*Sem período, cobre qualquer data. Sem status, conta todos os status de venda.
	 * Com status, só conta esse status, desde que ele seja de venda.*/
	public DashboardDTO resumo(LocalDate dataInicio, LocalDate dataFim, StatusPedido status) {
		Long empresaId = usuarioLogadoService.getEmpresaIdLogada();
		LocalDate inicio = dataInicio != null ? dataInicio : LocalDate.of(1900, 1, 1);
		LocalDate fim = dataFim != null ? dataFim : LocalDate.of(9999, 12, 31);
		if (inicio.isAfter(fim)) {
			throw new MsgApiException("A data inicial não pode ser depois da data final.");
		}

		List<StatusPedido> statusConsiderados;
		if (status == null) {
			statusConsiderados = StatusPedido.STATUS_DE_VENDA;
		} else if (StatusPedido.STATUS_DE_VENDA.contains(status)) {
			statusConsiderados = List.of(status);
		} else {
			throw new MsgApiException("O status " + status.getDescricao()
					+ " não conta como venda realizada. Use um status a partir de Pagamento Aprovado.");
		}

		List<Pedido> vendas = pedidoRepository.vendasNoPeriodo(inicio, fim, statusConsiderados, empresaId);

		DashboardDTO dto = new DashboardDTO();
		dto.setPeriodoInicio(inicio);
		dto.setPeriodoFim(fim);
		dto.setTotalVendas(vendas.size());
		dto.setFaturamento(vendas.stream()
				.map(Pedido::getTotal)
				.reduce(BigDecimal.ZERO, BigDecimal::add));
		dto.setClientesAtivos(vendas.stream()
				.map(Pedido::getCliente)
				.filter(Objects::nonNull)
				.map(c -> c.getId())
				.distinct()
				.count());
		dto.setChamadosAbertos(chamadoRepository.contarNaoFinalizados(CHAMADOS_FINALIZADOS, empresaId));
		dto.setProdutosMaisVendidos(produtosMaisVendidos(inicio, fim, statusConsiderados, empresaId));
		return dto;
	}

	private List<ProdutoVendidoDTO> produtosMaisVendidos(LocalDate inicio, LocalDate fim,
			List<StatusPedido> status, Long empresaId) {
		return itemPedidoRepository.produtosMaisVendidos(inicio, fim, status, empresaId).stream()
				.limit(TOP_PRODUTOS)
				.map(linha -> {
					ProdutoVendidoDTO p = new ProdutoVendidoDTO();
					p.setProdutoId((Long) linha[0]);
					p.setProdutoNome((String) linha[1]);
					p.setQuantidade(((Number) linha[2]).doubleValue());
					p.setTotal(linha[3] == null ? BigDecimal.ZERO : new BigDecimal(linha[3].toString()));
					return p;
				})
				.toList();
	}
}
