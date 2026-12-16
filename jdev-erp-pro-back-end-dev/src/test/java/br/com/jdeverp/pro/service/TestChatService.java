package br.com.jdeverp.pro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.MessagingException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import br.com.jdeverp.pro.dto.ChamadoDTO;
import br.com.jdeverp.pro.dto.MensagemDTO;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Empresa;
import br.com.jdeverp.pro.model.Mensagem;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.security.UsuarioAutenticado;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

@ExtendWith(MockitoExtension.class)
public class TestChatService {

	private static final Long EMPRESA_ID = 10L;
	private static final Long ATENDENTE_ID = 1L;
	private static final Long CLIENTE_ID = 2L;
	private static final Long CHAMADO_ID = 5L;

	@Mock
	private JwtService jwtService;

	@Mock
	private UsuarioDetailsService usuarioDetailsService;

	@Mock
	private ChamadoService chamadoService;

	@Mock
	private MensagemService mensagemService;

	@InjectMocks
	private ChatService chatService;

	private static Usuario usuario(Long id) {
		Empresa empresa = new Empresa();
		empresa.setId(EMPRESA_ID);
		empresa.setVersion(0L);
		Usuario usuario = new Usuario();
		usuario.setId(id);
		usuario.setVersion(0L);
		usuario.setLogin("u" + id);
		usuario.setEmpresa(empresa);
		return usuario;
	}

	/* Conexão já autenticada, como depois do CONNECT */
	private static Authentication conexao(Long usuarioId) {
		UsuarioAutenticado principal = new UsuarioAutenticado(usuario(usuarioId));
		return new UsernamePasswordAuthenticationToken(principal, "token", principal.getAuthorities());
	}

	private static ChamadoDTO chamado() {
		ChamadoDTO dto = new ChamadoDTO();
		dto.setId(CHAMADO_ID);
		dto.setVersion(0L);
		dto.setAtendenteId(ATENDENTE_ID);
		dto.setClienteId(CLIENTE_ID);
		return dto;
	}

	// ==================== autenticar ====================

	@Test
	public void testAutenticarTokenDeAcesso() {
		when(jwtService.extrairLogin("token")).thenReturn("u1");
		when(jwtService.extrairTipo("token")).thenReturn(JwtService.TIPO_ACESSO);
		when(usuarioDetailsService.loadUserByUsername("u1")).thenReturn(usuario(ATENDENTE_ID));

		Authentication auth = chatService.autenticar("token");

		assertEquals(ATENDENTE_ID, ((UsuarioAutenticado) auth.getPrincipal()).getUsuario().getId());
		verify(usuarioDetailsService).existsByTokenParaUser("token");
	}

	@Test
	public void testAutenticarRecusaRefreshToken() {
		when(jwtService.extrairLogin("refresh")).thenReturn("u1");
		when(jwtService.extrairTipo("refresh")).thenReturn(JwtService.TIPO_REFRESH);

		assertThrows(MessagingException.class, () -> chatService.autenticar("refresh"));
		verify(usuarioDetailsService, never()).existsByTokenParaUser(any());
	}

	@Test
	public void testAutenticarTokenVencidoOuInvalido() {
		when(jwtService.extrairLogin("vencido")).thenThrow(new ExpiredJwtException(null, null, "vencido"));
		when(jwtService.extrairLogin("lixo")).thenThrow(new JwtException("assinatura"));

		MessagingException expirado = assertThrows(MessagingException.class, () -> chatService.autenticar("vencido"));
		MessagingException invalido = assertThrows(MessagingException.class, () -> chatService.autenticar("lixo"));

		assertEquals("Token de acesso inválido.", expirado.getMessage());
		assertEquals("Token de acesso inválido.", invalido.getMessage());
	}

	@Test
	public void testAutenticarSessaoSubstituidaOuUsuarioBloqueado() {
		when(jwtService.extrairLogin("antigo")).thenReturn("u1");
		when(jwtService.extrairTipo("antigo")).thenReturn(JwtService.TIPO_ACESSO);
		org.mockito.Mockito.doThrow(new MsgApiException("Sessão encerrada ou substituída por um novo login, faça login novamente."))
				.when(usuarioDetailsService).existsByTokenParaUser("antigo");

		MessagingException erro = assertThrows(MessagingException.class, () -> chatService.autenticar("antigo"));
		assertTrue(erro.getMessage().contains("substituída"));

		when(jwtService.extrairLogin("bloqueado")).thenReturn("u2");
		when(jwtService.extrairTipo("bloqueado")).thenReturn(JwtService.TIPO_ACESSO);
		when(usuarioDetailsService.loadUserByUsername("u2")).thenThrow(new UsernameNotFoundException("não"));
		assertThrows(MessagingException.class, () -> chatService.autenticar("bloqueado"));
	}

	// ==================== exigirAcessoAoChamado ====================

	@Test
	public void testExigirAcessoAoChamadoNaoVisivel() {
		when(chamadoService.buscarPorId(CHAMADO_ID, EMPRESA_ID)).thenReturn(Optional.empty());

		assertThrows(MessagingException.class, () -> chatService.exigirAcessoAoChamado(CHAMADO_ID, conexao(3L)));
	}

	@Test
	public void testExigirAcessoAoChamadoVisivel() {
		when(chamadoService.buscarPorId(CHAMADO_ID, EMPRESA_ID)).thenReturn(Optional.of(chamado()));

		chatService.exigirAcessoAoChamado(CHAMADO_ID, conexao(ATENDENTE_ID));
	}

	// ==================== enviar ====================

	@Test
	public void testEnviarConteudoVazioNaoGrava() {
		assertThrows(MsgApiException.class, () -> chatService.enviar(CHAMADO_ID, "   ", conexao(CLIENTE_ID)));
		verifyNoInteractions(mensagemService);
	}

	@Test
	public void testEnviarSoParticipantesDoChamado() {
		when(chamadoService.buscarPorId(CHAMADO_ID, EMPRESA_ID)).thenReturn(Optional.of(chamado()));

		MsgApiException erro = assertThrows(MsgApiException.class,
				() -> chatService.enviar(CHAMADO_ID, "oi", conexao(3L)));

		assertEquals(HttpStatus.FORBIDDEN, erro.getStatus());
		verifyNoInteractions(mensagemService);
	}

	@Test
	public void testEnviarGravaComOChamadoEsASPartes() {
		when(chamadoService.buscarPorId(CHAMADO_ID, EMPRESA_ID)).thenReturn(Optional.of(chamado()));
		when(mensagemService.salvar(any(Mensagem.class))).thenReturn(new MensagemDTO());

		chatService.enviar(CHAMADO_ID, "  Não imprime  ", conexao(CLIENTE_ID));

		ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
		verify(mensagemService).salvar(captor.capture());
		Mensagem gravada = captor.getValue();
		assertEquals("Não imprime", gravada.getConteudo());
		assertFalse(gravada.getLida());
		assertEquals(CHAMADO_ID, gravada.getChamado().getId());
		assertEquals(ATENDENTE_ID, gravada.getAtendente().getId());
		assertEquals(CLIENTE_ID, gravada.getCliente().getId());
	}
}
