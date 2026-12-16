package br.com.jdeverp.pro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.jdeverp.pro.dto.DashboardDTO;
import br.com.jdeverp.pro.enums.StatusChamado;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.repository.ChamadoRepository;
import br.com.jdeverp.pro.repository.ItemPedidoRepository;
import br.com.jdeverp.pro.repository.PedidoRepository;

@ExtendWith(MockitoExtension.class)
public class TestDashboardService {

	private static final Long EMPRESA_ID = 10L;

	@Mock
	private PedidoRepository pedidoRepository;

	@Mock
	private ItemPedidoRepository itemPedidoRepository;

	@Mock
	private ChamadoRepository chamadoRepository;

	@Mock
	private UsuarioLogadoService usuarioLogadoService;

	@InjectMocks
	private DashboardService dashboardService;

	@Test
	public void testResumoContaVendasFaturamentoClientesEChamados() {
		lenient().when(usuarioLogadoService.getEmpresaIdLogada()).thenReturn(EMPRESA_ID);
		when(pedidoRepository.vendasNoPeriodo(any(LocalDate.class), any(LocalDate.class), anyList(), eq(EMPRESA_ID)))
				.thenReturn(List.of(pedido(1L, "100.00"), pedido(1L, "50.50"), pedido(2L, "0.00")));
		when(chamadoRepository.contarNaoFinalizados(anyList(), eq(EMPRESA_ID))).thenReturn(4L);
		when(itemPedidoRepository.produtosMaisVendidos(any(LocalDate.class), any(LocalDate.class), anyList(),
				eq(EMPRESA_ID)))
				.thenReturn(List.<Object[]>of(new Object[] { 7L, "Caneta", 3.0, new BigDecimal("30.00") }));

		DashboardDTO dto = dashboardService.resumo(null, null, null);

		assertEquals(3, dto.getTotalVendas());
		assertEquals(new BigDecimal("150.50"), dto.getFaturamento());
		assertEquals(2, dto.getClientesAtivos());
		assertEquals(4, dto.getChamadosAbertos());
		assertEquals(1, dto.getProdutosMaisVendidos().size());
		assertEquals("Caneta", dto.getProdutosMaisVendidos().get(0).getProdutoNome());
		assertEquals(3.0, dto.getProdutosMaisVendidos().get(0).getQuantidade());
	}

	@Test
	public void testResumoRecusaStatusQueNaoEhVenda() {
		lenient().when(usuarioLogadoService.getEmpresaIdLogada()).thenReturn(EMPRESA_ID);

		MsgApiException erro = assertThrows(MsgApiException.class,
				() -> dashboardService.resumo(null, null, StatusPedido.CANCELADO));

		assertTrue(erro.getMessage().contains("não conta como venda"));
	}

	@Test
	public void testResumoRecusaPeriodoInvertido() {
		lenient().when(usuarioLogadoService.getEmpresaIdLogada()).thenReturn(EMPRESA_ID);

		assertThrows(MsgApiException.class, () -> dashboardService.resumo(
				LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 1), null));
	}

	private Pedido pedido(Long clienteId, String total) {
		Usuario cliente = new Usuario();
		cliente.setId(clienteId);
		cliente.setVersion(0L);
		Pedido pedido = new Pedido();
		pedido.setCliente(cliente);
		pedido.setTotal(new BigDecimal(total));
		pedido.setStatusPedido(StatusPedido.ENTREGUE);
		return pedido;
	}
}
