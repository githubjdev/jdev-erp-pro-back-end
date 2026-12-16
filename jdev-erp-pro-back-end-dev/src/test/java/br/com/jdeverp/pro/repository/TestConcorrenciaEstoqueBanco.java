package br.com.jdeverp.pro.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.jdeverp.pro.app.JDevERPPROApplication;
import br.com.jdeverp.pro.enums.FormaPagamento;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.enums.TipoClienteFuncionario;
import br.com.jdeverp.pro.enums.TipoPedido;
import br.com.jdeverp.pro.enums.TipoPessoa;
import br.com.jdeverp.pro.enums.UnidadeMedida;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Categoria;
import br.com.jdeverp.pro.model.ClienteFuncionario;
import br.com.jdeverp.pro.model.Empresa;
import br.com.jdeverp.pro.model.ItemPedido;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.model.Pessoa;
import br.com.jdeverp.pro.model.Produto;
import br.com.jdeverp.pro.model.Role;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.security.UsuarioAutenticado;
import br.com.jdeverp.pro.service.PedidoService;

/**
 * Concorrência de estoque contra o PostgreSQL real. Sem transação de teste:
 * as threads precisam enxergar os dados já commitados, e o que o teste cria é
 * apagado no fim, identificado pela marca única desta execução.
 */
@SpringBootTest(classes = JDevERPPROApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(locations = "classpath:application.properties")
public class TestConcorrenciaEstoqueBanco {

	private static final Long EMPRESA_ID = 1L;
	private static final String MARCA = "conc" + Long.toString(System.nanoTime(), 36);

	@Autowired private PedidoService pedidoService;
	@Autowired private JdbcTemplate jdbcTemplate;
	@Autowired private PlatformTransactionManager transactionManager;
	@Autowired private br.com.jdeverp.pro.repository.EmpresaRepository empresaRepository;
	@Autowired private br.com.jdeverp.pro.repository.PessoaRepository pessoaRepository;
	@Autowired private br.com.jdeverp.pro.repository.ClienteFuncionarioRepository clienteFuncionarioRepository;
	@Autowired private br.com.jdeverp.pro.repository.UsuarioRepository usuarioRepository;
	@Autowired private br.com.jdeverp.pro.repository.CategoriaRepository categoriaRepository;
	@Autowired private br.com.jdeverp.pro.repository.ProdutoRepository produtoRepository;
	@Autowired private br.com.jdeverp.pro.repository.PedidoRepository pedidoRepository;
	@Autowired private br.com.jdeverp.pro.repository.ItemPedidoRepository itemPedidoRepository;
	@Autowired private br.com.jdeverp.pro.repository.RoleRepository roleRepository;

	private static int contador = 0;
	private Usuario vendedor;
	private Empresa empresa;

	@BeforeAll
	void prepararAtor() {
		empresa = empresaRepository.findById(EMPRESA_ID).orElseThrow();
		Pessoa pessoa = new Pessoa();
		pessoa.setNome("Pessoa concorrencia " + MARCA);
		pessoa.setTipoPessoa(TipoPessoa.FISICA);
		pessoa.setCpf(gerarCpf());
		pessoa.setEmail("conc." + MARCA + "@teste.com.br");
		pessoa.setTelefone("44 99999-0000");
		pessoa.setAtivo(true);
		pessoa.setDataCadastro(LocalDate.now());
		pessoa.setCep("87000-000");
		pessoa.setLogradouro("Rua Teste");
		pessoa.setBairro("Centro");
		pessoa.setEstado("PR");
		pessoa.setCidade("Maringá");
		pessoa.setPais("Brasil");
		pessoa.setEmpresa(empresa);
		pessoa = pessoaRepository.saveAndFlush(pessoa);

		ClienteFuncionario clienteFuncionario = new ClienteFuncionario();
		clienteFuncionario.setTipoClienteFuncionario(TipoClienteFuncionario.FUNCIONARIO);
		clienteFuncionario.setPessoa(pessoa);
		clienteFuncionario.setEmpresa(empresa);
		clienteFuncionario = clienteFuncionarioRepository.saveAndFlush(clienteFuncionario);

		Usuario usuario = new Usuario();
		usuario.setLogin("conc." + MARCA + ".vendedor");
		usuario.setSenha("hash-" + MARCA);
		usuario.setLiberado(true);
		usuario.setClienteFuncionario(clienteFuncionario);
		usuario.setEmpresa(empresa);
		usuario = usuarioRepository.saveAndFlush(usuario);
		clienteFuncionario.setUsuario(usuario);
		clienteFuncionarioRepository.saveAndFlush(clienteFuncionario);

		/* Só para o contexto de segurança das threads: o papel não é gravado em role_usuario */
		Role vendedorRole = roleRepository.findAll().stream()
				.filter(r -> "ROLE_VENDEDOR".equals(r.getAcesso())).findFirst().orElseThrow();
		List<Role> acessos = new ArrayList<>();
		acessos.add(vendedorRole);
		usuario.setAcessos(acessos);
		vendedor = usuario;
	}

	@AfterAll
	void apagarDadosDoTeste() {
		String marca = "%" + MARCA + "%";
		new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
		jdbcTemplate.update("delete from movimentacao_produto where produto_id in (select id from produto where sku like ?)", marca);
		jdbcTemplate.update("delete from item_pedido where pedido_id in (select id from pedido where numero_pedido like ?)", marca);
		jdbcTemplate.update("delete from pedido where numero_pedido like ?", marca);
		jdbcTemplate.update("delete from produto where sku like ?", marca);
		jdbcTemplate.update("delete from categoria where nome like ?", marca);
		jdbcTemplate.update("update cliente_funcionario set usuario_id = null where usuario_id in (select id from usuario where login like ?)", marca);
		jdbcTemplate.update("delete from usuario where login like ?", marca);
		jdbcTemplate.update("delete from cliente_funcionario where pessoa_id in (select id from pessoa where email like ?)", marca);
		jdbcTemplate.update("delete from pessoa where email like ?", marca);
		});
	}

	// ==================== Cenários ====================

	/** Última unidade: dois pedidos disputam uma única peça. Só um pode faturar. */
	@Test
	public void testUltimaUnidadeSoVendeUmaVez() throws Exception {
		Produto produto = novoProduto(1.0);
		Pedido a = novoPedidoSeparado(produto, 1.0);
		Pedido b = novoPedidoSeparado(produto, 1.0);

		List<String> resultados = alterarEmParalelo(List.of(a.getId(), b.getId()));

		assertEquals(1, resultados.stream().filter("OK"::equals).count(), resultados.toString());
		assertTrue(resultados.stream().anyMatch(r -> r.contains("Estoque insuficiente")), resultados.toString());
		assertEquals(0.0, estoque(produto), "a peça vendida não pode sobrar nem ficar negativa");
		assertEquals(1L, movimentos(produto), "uma única saída de estoque");
		assertEquals(1L, faturados(a, b), "exatamente um pedido faturou");
	}

	/** Baixa dupla: o mesmo pedido recebe dois pedidos de faturamento ao mesmo tempo. A baixa acontece uma vez. */
	@Test
	public void testMesmoPedidoNaoBaixaEstoqueDuasVezes() throws Exception {
		Produto produto = novoProduto(10.0);
		Pedido pedido = novoPedidoSeparado(produto, 2.0);

		List<String> resultados = alterarEmParalelo(List.of(pedido.getId(), pedido.getId()));

		assertEquals(1, resultados.stream().filter("OK"::equals).count(), resultados.toString());
		assertEquals(8.0, estoque(produto), "a quantidade do pedido saiu uma única vez");
		assertEquals(1L, movimentos(produto));
		assertTrue(buscarPedido(pedido).getEstoqueBaixado());
	}

	/** Seis vendas de uma peça de estoque três: só três fecham, e o estoque nunca fica negativo. */
	@Test
	public void testSeisVendasParaTresUnidadesNaoPassamDoEstoque() throws Exception {
		Produto produto = novoProduto(3.0);
		List<Long> pedidos = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			pedidos.add(novoPedidoSeparado(produto, 1.0).getId());
		}

		List<String> resultados = alterarEmParalelo(pedidos);

		assertEquals(3, resultados.stream().filter("OK"::equals).count(), resultados.toString());
		assertEquals(0.0, estoque(produto));
		assertEquals(3L, movimentos(produto));
	}

	/** Última linha de defesa no banco: a CHECK do estoque recusa valor negativo mesmo fora da aplicação. */
	@Test
	public void testBancoRecusaEstoqueNegativo() {
		Produto produto = novoProduto(1.0);
		assertThrows(DataIntegrityViolationException.class,
				() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> jdbcTemplate.update("update produto set estoque = -1 where id = ?", produto.getId())));
		assertEquals(1.0, estoque(produto));
	}

	// ==================== Apoio ====================

	/** CPF com dígitos verificadores válidos (a validação da Pessoa exige). Mesma regra de TestContextoApi.gerarCpf. */
	private static String gerarCpf() {
		java.util.Random sorteio = new java.util.Random();
		int[] n = new int[11];
		for (int i = 0; i < 9; i++) {
			n[i] = sorteio.nextInt(10);
		}
		n[0] = 1 + sorteio.nextInt(9);
		n[9] = digitoCpf(n, 9);
		n[10] = digitoCpf(n, 10);
		return String.format("%d%d%d.%d%d%d.%d%d%d-%d%d", n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8], n[9], n[10]);
	}

	private static int digitoCpf(int[] n, int tamanho) {
		int soma = 0;
		for (int i = 0; i < tamanho; i++) {
			soma += n[i] * (tamanho + 1 - i);
		}
		int resto = 11 - soma % 11;
		return resto >= 10 ? 0 : resto;
	}

	/** Muda para FATURADO todos os pedidos ao mesmo tempo, cada um numa thread com o vendedor logado. */
	private List<String> alterarEmParalelo(List<Long> pedidoIds) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(pedidoIds.size());
		CountDownLatch largada = new CountDownLatch(1);
		List<Future<String>> futuros = new ArrayList<>();
		try {
			for (Long id : pedidoIds) {
				futuros.add(pool.submit(() -> {
					SecurityContextHolder.getContext().setAuthentication(
							new UsernamePasswordAuthenticationToken(new UsuarioAutenticado(vendedor), null, List.of()));
					try {
						largada.await();
						pedidoService.alterarStatus(id, StatusPedido.FATURADO, null);
						return "OK";
					} catch (MsgApiException erro) {
						return erro.getMessage();
					} finally {
						SecurityContextHolder.clearContext();
					}
				}));
			}
			largada.countDown();
			List<String> resultados = new ArrayList<>();
			for (Future<String> futuro : futuros) {
				resultados.add(futuro.get(60, TimeUnit.SECONDS));
			}
			return resultados;
		} finally {
			pool.shutdownNow();
		}
	}

	private Produto novoProduto(double estoque) {
		int n = ++contador;
		Categoria categoria = new Categoria();
		categoria.setNome("Categoria concorrencia " + MARCA + " " + n);
		categoria.setEmpresa(empresa);
		categoria = categoriaRepository.saveAndFlush(categoria);

		Produto produto = new Produto();
		produto.setNome("Produto concorrencia " + MARCA + " " + n);
		produto.setDescricao("Produto de teste de concorrência");
		produto.setImagem("imagem-base64");
		produto.setPreco(new BigDecimal("10.00"));
		produto.setEstoque(estoque);
		produto.setEstoqueMinimo(1.0);
		produto.setSku("CONC-" + MARCA + "-" + n);
		produto.setUnidadeMedida(UnidadeMedida.UNIDADE);
		produto.setCategoria(categoria);
		produto.setEmpresa(empresa);
		return produtoRepository.saveAndFlush(produto);
	}

	/** Pedido de venda já separado, pronto para faturar, com um item da quantidade informada. */
	private Pedido novoPedidoSeparado(Produto produto, double quantidade) {
		int n = ++contador;
		Pedido pedido = new Pedido();
		pedido.setNumeroPedido("CONC-" + MARCA + "-" + n);
		pedido.setStatusPedido(StatusPedido.SEPARADO);
		pedido.setFormaPagamento(FormaPagamento.PIX);
		pedido.setTipoPedido(TipoPedido.VENDA);
		pedido.setDataPedido(LocalDate.now());
		pedido.setTotal(new BigDecimal("10.00"));
		pedido.setEstoqueBaixado(false);
		pedido.setVendedor(vendedor);
		pedido.setCliente(vendedor);
		pedido.setEmpresa(empresa);
		pedido = pedidoRepository.saveAndFlush(pedido);

		ItemPedido item = new ItemPedido();
		item.setQuantidade(quantidade);
		item.setTotal(new BigDecimal("10.00"));
		item.setPedido(pedido);
		item.setProduto(produto);
		item.setEmpresa(empresa);
		itemPedidoRepository.saveAndFlush(item);
		return pedido;
	}

	private Pedido buscarPedido(Pedido pedido) {
		return pedidoRepository.buscarPorId(pedido.getId(), EMPRESA_ID).orElseThrow();
	}

	private double estoque(Produto produto) {
		return produtoRepository.buscarPorId(produto.getId(), EMPRESA_ID).orElseThrow().getEstoque();
	}

	private long movimentos(Produto produto) {
		Long total = jdbcTemplate.queryForObject("select count(*) from movimentacao_produto where produto_id = ?", Long.class, produto.getId());
		return total == null ? 0 : total;
	}

	private long faturados(Pedido... pedidos) {
		long total = 0;
		for (Pedido pedido : pedidos) {
			if (buscarPedido(pedido).getStatusPedido() == StatusPedido.FATURADO) {
				total++;
			}
		}
		return total;
	}
}
