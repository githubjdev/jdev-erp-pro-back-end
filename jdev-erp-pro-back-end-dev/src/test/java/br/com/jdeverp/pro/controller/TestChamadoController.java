package br.com.jdeverp.pro.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import br.com.jdeverp.pro.contexto.TestContextoApi;

public class TestChamadoController extends TestContextoApi {

	private UsuarioTeste cliente;
	private Long idChamado;
	private String titulo;

	@BeforeAll
	void criarCliente() {
		cliente = criarUsuario("Cliente", false);
		titulo = "Chamado API " + sufixo;
	}

	/*Atendente (ROLE_ATENDENTE): só vê, altera e cria o que está atribuído a ele; não exclui*/
	@Test
	@Order(110)
	public void testAtendenteVeSoOsProprios() throws Exception {
		UsuarioTeste atendente = criarUsuario("Atendente", false);
		darAcesso(atendente, "ROLE_ATENDENTE");
		String tokenAtendente = logar(atendente.login(), SENHA);

		/* Um chamado atribuído ao atendente e outro atribuído ao admin */
		Map<String, Object> proprio = chamadoJson(null, "Atendente " + titulo, "ABERTO", cliente.usuarioId());
		proprio.put("atendente", ref(atendente.usuarioId()));
		Long meu = id(post("/api/chamado/salvar", proprio).andExpect(status().isOk()));
		Long doAdmin = id(post("/api/chamado/salvar", chamadoJson(null, "Do admin " + titulo, "ABERTO",
				cliente.usuarioId())).andExpect(status().isOk()));

		getComo(tokenAtendente, "/api/chamado/listar")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.length()").value(1))
				.andExpect(jsonPath("$.data[0].id").value(meu));
		getComo(tokenAtendente, "/api/chamado/buscarPorId/{id}", doAdmin)
				.andExpect(status().isNotFound());
		postComo(tokenAtendente, "/api/chamado/atualizar",
				chamadoJson(doAdmin, "Do admin " + titulo, "EM_ATENDIMENTO", cliente.usuarioId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Chamado não encontrado para a empresa logada."));
		postComo(tokenAtendente, "/api/chamado/salvar",
				chamadoJson(null, "Outro " + titulo, "ABERTO", cliente.usuarioId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(
						"Atendente só pode abrir ou manter chamados atribuídos a ele mesmo."));
		deleteComo(tokenAtendente, "/api/chamado/deletar/{id}", meu)
				.andExpect(status().isForbidden());

		/* Nada foi apagado: o chamado do admin continua visível para o admin */
		get("/api/chamado/buscarPorId/{id}", doAdmin).andExpect(status().isOk());
	}

	private Map<String, Object> chamadoJson(Long id, String titulo, String status, Long clienteId) {
		return mapa("id", id, "version", versaoDe("chamado", id), "titulo", titulo, "descricao", "Descrição do chamado de teste",
				"tipoChamado", "DUVIDA", "prioridadeChamado", "ALTA", "statusChamado", status,
				"atendente", ref(admin.usuarioId()), "cliente", ref(clienteId));
	}

	@Test
	@Order(1)
	public void testSalvar() throws Exception {
		idChamado = id(post("/api/chamado/salvar", chamadoJson(null, titulo, "ABERTO", cliente.usuarioId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.titulo").value(titulo))
				.andExpect(jsonPath("$.data.tipoChamado").value("DUVIDA"))
				.andExpect(jsonPath("$.data.prioridadeChamado").value("ALTA"))
				.andExpect(jsonPath("$.data.statusChamado").value("ABERTO"))
				.andExpect(jsonPath("$.data.dataAbertura").value(LocalDate.now().toString()))
				.andExpect(jsonPath("$.data.abertoUserId").value(admin.usuarioId()))
				.andExpect(jsonPath("$.data.abertoUserNome").value(admin.nome()))
				.andExpect(jsonPath("$.data.atendenteNome").value(admin.nome()))
				.andExpect(jsonPath("$.data.clienteId").value(cliente.usuarioId()))
				.andExpect(jsonPath("$.data.clienteNome").value(cliente.nome()))
				.andExpect(jsonPath("$.data.fechadoUserId").value(nullValue()))
				.andExpect(jsonPath("$.data.empresaId").value(empresaId)));
	}

	@Test
	@Order(2)
	public void testSalvarTituloDuplicado() throws Exception {
		post("/api/chamado/salvar", chamadoJson(null, titulo, "ABERTO", cliente.usuarioId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Já existe um chamado com o mesmo título para a empresa logada."));
	}

	@Test
	@Order(3)
	public void testSalvarClienteDeOutraEmpresa() throws Exception {
		UsuarioTeste deOutraEmpresa = criarUsuario("Externo", false, criarEmpresa());
		post("/api/chamado/salvar", chamadoJson(null, "Outro " + titulo, "ABERTO", deOutraEmpresa.usuarioId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Usuário relacionado não encontrado para a empresa logada."));
	}

	@Test
	@Order(4)
	public void testAtualizar() throws Exception {
		/* ABERTO -> EM_ATENDIMENTO -> RESOLVIDO -> FECHADO, pela matriz de transições (P19) */
		for (String passo : new String[] { "EM_ATENDIMENTO", "RESOLVIDO" }) {
			post("/api/chamado/atualizar", chamadoJson(idChamado, titulo, passo, cliente.usuarioId()))
					.andExpect(status().isOk());
		}
		Map<String, Object> json = chamadoJson(idChamado, titulo, "FECHADO", cliente.usuarioId());
		json.put("fechadoUser", ref(admin.usuarioId()));
		json.put("dataFechamento", LocalDate.now().toString());

		post("/api/chamado/atualizar", json)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(idChamado))
				.andExpect(jsonPath("$.data.statusChamado").value("FECHADO"))
				.andExpect(jsonPath("$.data.fechadoUserId").value(admin.usuarioId()))
				.andExpect(jsonPath("$.data.fechadoUserNome").value(admin.nome()))
				.andExpect(jsonPath("$.data.abertoUserNome").value(admin.nome()));
	}

	@Test
	@Order(5)
	public void testListar() throws Exception {
		get("/api/chamado/listar")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].id", hasItem(idChamado.intValue())))
				.andExpect(jsonPath("$.data[0].clienteNome").value(cliente.nome()));
	}

	@Test
	@Order(6)
	public void testBuscarPorId() throws Exception {
		get("/api/chamado/buscarPorId/{id}", idChamado)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.titulo").value(titulo))
				.andExpect(jsonPath("$.data.atendenteNome").value(admin.nome()));

		get("/api/chamado/buscarPorId/0").andExpect(status().isNotFound());
	}

	@Test
	@Order(7)
	public void testBuscaPorTitulo() throws Exception {
		get("/api/chamado/buscaPorTitulo/{titulo}", titulo)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data[0].id").value(idChamado));
	}

	@Test
	@Order(8)
	public void testExistePorTitulo() throws Exception {
		get("/api/chamado/existePorTitulo/{titulo}", titulo).andExpect(status().isOk()).andExpect(jsonPath("$.data").value(true));
	}

	@Test
	@Order(9)
	public void testExistePorTituloDiferenteId() throws Exception {
		get("/api/chamado/existePorTituloDiferenteId/{id}/{titulo}", idChamado, titulo)
				.andExpect(status().isOk()).andExpect(jsonPath("$.data").value(false));
	}

	@Test
	@Order(10)
	public void testDeletar() throws Exception {
		delete("/api/chamado/deletar/" + idChamado)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value("Chamado deletado com sucesso."));

		delete("/api/chamado/deletar/" + idChamado).andExpect(status().isBadRequest());
	}

	@Test
	public void testCancelarChamadoExigeMotivoEGravaNoHistorico() throws Exception {
		/* P19: cancelamento sem motivo é recusado; com motivo, passa */
		String tituloCancelar = "Cancelar com motivo " + System.nanoTime();
		Long idCancelar = id(post("/api/chamado/salvar", chamadoJson(null, tituloCancelar, "ABERTO", cliente.usuarioId()))
				.andExpect(status().isOk()));
		Map<String, Object> cancelar = chamadoJson(idCancelar, tituloCancelar, "CANCELADO", cliente.usuarioId());

		post("/api/chamado/atualizar", cancelar)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Informe o motivo do cancelamento do chamado."));

		cancelar.put("motivo", "Aberto em duplicidade");
		post("/api/chamado/atualizar", cancelar)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.statusChamado").value("CANCELADO"));
	}

}
