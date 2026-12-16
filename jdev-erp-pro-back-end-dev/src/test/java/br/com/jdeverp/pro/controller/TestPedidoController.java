package br.com.jdeverp.pro.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import br.com.jdeverp.pro.contexto.TestContextoApi;

public class TestPedidoController extends TestContextoApi {

	private UsuarioTeste cliente;
	private Long idPedido;
	private Long idPedido2;
	private String numero;

	@BeforeAll
	void criarCliente() {
		cliente = criarUsuario("Cliente", false);
		numero = "PED-" + sufixo;
	}

	private Map<String, Object> pedidoJson(Long id, String numero, String status) {
		return mapa("id", id, "version", versaoDe("pedido", id), "numeroPedido", numero, "statusPedido", status, "formaPagamento", "CARTAO_CREDITO",
				"tipoPedido", "VENDA", "dataPedido", LocalDate.now().toString(), "subTotal", 100.0, "desconto", 0,
				"frete", 10.5, "taxas", 0, "total", 110.5, "observacao", "Pedido de teste",
				"vendedor", ref(admin.usuarioId()), "cliente", ref(cliente.usuarioId()));
	}

	@Test
	@Order(1)
	public void testSalvar() throws Exception {
		idPedido = id(post("/api/pedido/salvar", pedidoJson(null, numero, "AGUARDANDO_PAGAMENTO"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.numeroPedido").value(numero))
				.andExpect(jsonPath("$.data.statusPedido").value("AGUARDANDO_PAGAMENTO"))
				.andExpect(jsonPath("$.data.formaPagamento").value("CARTAO_CREDITO"))
				.andExpect(jsonPath("$.data.tipoPedido").value("VENDA"))
				.andExpect(jsonPath("$.data.total").value(10.5))
				.andExpect(jsonPath("$.data.vendedorId").value(admin.usuarioId()))
				.andExpect(jsonPath("$.data.vendedorNome").value(admin.nome()))
				.andExpect(jsonPath("$.data.clienteNome").value(cliente.nome()))
				.andExpect(jsonPath("$.data.empresaId").value(empresaId)));

		idPedido2 = id(post("/api/pedido/salvar", pedidoJson(null, numero + "-2", "AGUARDANDO_PAGAMENTO"))
				.andExpect(status().isOk()));
	}

	@Test
	@Order(2)
	public void testSalvarNumeroDuplicado() throws Exception {
		post("/api/pedido/salvar", pedidoJson(null, numero, "AGUARDANDO_PAGAMENTO"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Já existe um pedido com o mesmo número para a empresa logada."));
	}

	@Test
	@Order(3)
	public void testSalvarComEnumInvalido() throws Exception {
		post("/api/pedido/salvar", pedidoJson(null, numero + "-x", "STATUS_QUE_NAO_EXISTE"))
				.andExpect(status().isBadRequest());
	}

	@Test
	@Order(4)
	public void testAtualizar() throws Exception {
		post("/api/pedido/atualizar", pedidoJson(idPedido, numero, "PAGAMENTO_APROVADO"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(idPedido))
				.andExpect(jsonPath("$.data.statusPedido").value("AGUARDANDO_PAGAMENTO"))
				.andExpect(jsonPath("$.data.vendedorNome").value(admin.nome()));
	}

	@Test
	@Order(5)
	public void testListar() throws Exception {
		get("/api/pedido/listar").andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(2)));
		get("/api/pedido/listarTodos").andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id", hasItem(idPedido.intValue())));
	}

	@Test
	@Order(6)
	public void testBuscaPorNumeroPedido() throws Exception {
		get("/api/pedido/buscaPorNumeroPedido/{n}", numero + "-2")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].id").value(idPedido2));
	}

	@Test
	@Order(7)
	public void testExistePorNumeroPedido() throws Exception {
		get("/api/pedido/existePorNumeroPedido/{n}", numero).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(true));
		get("/api/pedido/existePorNumeroPedidoDiferenteId/{id}/{n}", idPedido2, numero + "-2")
				.andExpect(status().isOk()).andExpect(jsonPath("$.data").value(false));
	}

	@Test
	@Order(8)
	public void testBuscarPorId() throws Exception {
		get("/api/pedido/buscarPorId/{id}", idPedido)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.numeroPedido").value(numero))
				.andExpect(jsonPath("$.data.clienteId").value(cliente.usuarioId()));

		get("/api/pedido/buscarPorId/0").andExpect(status().isNotFound());
	}

	@Test
	@Order(9)
	public void testExistePorId() throws Exception {
		get("/api/pedido/existePorId/{id}", idPedido).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(true));
	}

	@Test
	@Order(10)
	public void testBuscarPorIds() throws Exception {
		post("/api/pedido/buscarPorIds", ids(idPedido, idPedido2))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data", hasSize(2)))
				.andExpect(jsonPath("$.data[0].vendedorNome").value(admin.nome()));
	}

	@Test
	@Order(11)
	public void testTotalEPaginado() throws Exception {
		get("/api/pedido/total").andExpect(status().isOk()).andExpect(jsonPath("$.data").value(2));
		get("/api/pedido/paginado?page=0&size=1&sort=id&direction=desc")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.content", hasSize(1)))
				.andExpect(jsonPath("$.data.content[0].id").value(idPedido2));
	}

	@Test
	@Order(12)
	public void testDeletarTodosPorIds() throws Exception {
		delete("/api/pedido/deletarTodosPorIds", ids(idPedido2)).andExpect(status().isNoContent());
		get("/api/pedido/existePorId/{id}", idPedido2).andExpect(jsonPath("$.data").value(false));

		delete("/api/pedido/deletarTodosPorIds", ids(idPedido2))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Pedidos não encontrados ou já deletados: [" + idPedido2 + "]"));
	}

	@Test
	@Order(13)
	public void testDeletar() throws Exception {
		delete("/api/pedido/deletar/" + idPedido)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("Pedido deletado com sucesso."));
		delete("/api/pedido/deletar/" + idPedido).andExpect(status().isBadRequest());
	}

	@Test
	@Order(14)
	public void testDeletarTodos() throws Exception {
		post("/api/pedido/salvar", pedidoJson(null, numero + "-3", "AGUARDANDO_PAGAMENTO")).andExpect(status().isOk());

		delete("/api/pedido/deletarTodos").andExpect(status().isOk()).andExpect(jsonPath("$.data").value(1));
		get("/api/pedido/total").andExpect(jsonPath("$.data").value(0));
		delete("/api/pedido/deletarTodos").andExpect(status().isBadRequest());
	}


	@Test
	@Order(100)
	public void testListarPaginado() throws Exception {
		conferirPaginado("/api/pedido/paginado");
	}

	@Test
	@Order(101)
	public void testFiltrar() throws Exception {
		/* Período antigo: nenhum pedido da empresa de teste */
		get("/api/pedido/filtrar?dataInicio={inicio}&dataFim={fim}", "1900-01-01", "1900-12-31")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data", hasSize(0)));
		get("/api/pedido/filtrar?status={status}", "CANCELADO")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data").isArray());
		get("/api/pedido/filtrar?dataInicio={inicio}&dataFim={fim}", "2030-02-01", "2030-01-01")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("A data inicial não pode ser depois da data final."));
	}

}
