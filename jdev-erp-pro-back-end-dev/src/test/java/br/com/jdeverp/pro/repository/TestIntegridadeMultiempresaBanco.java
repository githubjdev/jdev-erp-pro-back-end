package br.com.jdeverp.pro.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import br.com.jdeverp.pro.contexto.TestContextoRepository;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.enums.TipoMovimentacaoProduto;
import br.com.jdeverp.pro.model.Empresa;
import br.com.jdeverp.pro.model.ItemPedido;
import br.com.jdeverp.pro.model.MovimentacaoProduto;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.model.PedidoStatusHistorico;
import br.com.jdeverp.pro.model.Pessoa;
import br.com.jdeverp.pro.model.Produto;

/**
 * Integridade no próprio banco (migrações V20261216_100000 e V20261216_110000): o PostgreSQL recusa vincular
 * um registro a outra empresa, mesmo que a aplicação não cheque. Testes no banco dev, com rollback.
 */
public class TestIntegridadeMultiempresaBanco extends TestContextoRepository {

	@Autowired
	private PlanoRepository planoRepository;

	@Autowired
	private PedidoStatusHistoricoRepository pedidoStatusHistoricoRepository;

	@Autowired
	private JdbcTemplate jdbc;

	/** Empresa nova, com uma pessoa nova (a pessoa nasce na empresa 1, como em TestEmpresaRepository). */
	private Empresa outraEmpresa() {
		Pessoa pessoa = novaPessoa(unico("Empresa Alheia"));
		Empresa empresa = new Empresa();
		empresa.setPlano(planoRepository.findAll().get(0));
		empresa.setPessoa(pessoa);
		empresa.setLogoMarca("logo");
		empresa.setPlanoAtivo(true);
		empresa.setBloqueio(false);
		return empresaRepository.saveAndFlush(empresa);
	}

	@Test
	public void testItemNaoPodeSerDeOutraEmpresaQueOPedido() {
		Pedido pedido = novoPedido(unico("PED").replace(' ', '-'));
		Produto produto = novoProduto(unico("Cabo"));

		ItemPedido alheio = new ItemPedido();
		alheio.setQuantidade(1.0);
		alheio.setTotal(new BigDecimal("10.00"));
		alheio.setPedido(pedido);
		alheio.setProduto(produto);
		alheio.setEmpresa(outraEmpresa());

		assertThrows(DataIntegrityViolationException.class, () -> itemPedidoRepository.saveAndFlush(alheio));
	}

	@Test
	public void testMovimentacaoNaoPodeUsarProdutoDeOutraEmpresa() {
		Produto produto = novoProduto(unico("Teclado"));

		MovimentacaoProduto alheia = new MovimentacaoProduto();
		alheia.setQuantidade(3.0);
		alheia.setValor(new BigDecimal("30.00"));
		alheia.setTipoMovimentacaoProduto(TipoMovimentacaoProduto.ENTRADA_COMPRA);
		alheia.setDataMovimento(java.time.LocalDate.now());
		alheia.setProduto(produto);
		alheia.setEmpresa(outraEmpresa());

		assertThrows(DataIntegrityViolationException.class, () -> movimentacaoProdutoRepository.saveAndFlush(alheia));
	}

	@Test
	public void testMesmaEmpresaContinuaSendoAceita() {
		Pedido pedido = novoPedido(unico("PED").replace(' ', '-'));
		Produto produto = novoProduto(unico("Mouse"));

		ItemPedido item = novoItem(pedido, produto);

		assertEquals(pedido.getId(), item.getPedido().getId());
	}

	@Test
	public void testApagarPedidoComHistoricoContinuaPossivel() {
		/* A FK composta do histórico mantém o ON DELETE CASCADE: apagar o pedido não pode ser bloqueado pelo histórico */
		Pedido pedido = novoPedido(unico("PED").replace(' ', '-'));
		PedidoStatusHistorico historico = new PedidoStatusHistorico();
		historico.setPedido(pedido);
		historico.setStatusAnterior(StatusPedido.AGUARDANDO_PAGAMENTO);
		historico.setStatusNovo(StatusPedido.PAGAMENTO_APROVADO);
		historico.setUsuario(pedido.getVendedor());
		historico.setDataHora(LocalDateTime.now());
		historico.setEmpresa(empresa());
		pedidoStatusHistoricoRepository.saveAndFlush(historico);

		int apagados = jdbc.update("DELETE FROM public.pedido WHERE id = ?", pedido.getId());
		Integer sobrando = jdbc.queryForObject("SELECT count(*) FROM public.pedido_status_historico WHERE pedido_id = ?",
				Integer.class, pedido.getId());

		assertEquals(1, apagados);
		assertEquals(0, sobrando);
	}

	@Test
	public void testValoresMonetariosSaoNumericComDuasCasas() {
		String tipo = jdbc.queryForObject("SELECT data_type FROM information_schema.columns "
				+ "WHERE table_schema = 'public' AND table_name = 'produto' AND column_name = 'preco'", String.class);
		Integer escala = jdbc.queryForObject("SELECT numeric_scale FROM information_schema.columns "
				+ "WHERE table_schema = 'public' AND table_name = 'produto' AND column_name = 'preco'", Integer.class);

		assertEquals("numeric", tipo);
		assertEquals(2, escala);
	}
}
