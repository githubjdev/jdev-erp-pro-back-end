package br.com.jdeverp.pro.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.core.Authentication;

import br.com.jdeverp.pro.service.ChatService;

@ExtendWith(MockitoExtension.class)
public class TestAutenticacaoWebSocket {

	private static final String TOKEN = "token-de-acesso";

	@Mock
	private ChatService chatService;

	@Mock
	private MessageChannel canal;

	@InjectMocks
	private AutenticacaoWebSocket autenticacao;

	/* Frame CONNECT com o header Authorization informado (ou sem ele, se null) */
	private static Message<byte[]> connect(String authorization) {
		StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
		if (authorization != null) {
			accessor.setNativeHeader("Authorization", authorization);
		}
		accessor.setSessionAttributes(new HashMap<>());
		accessor.setLeaveMutable(true);
		return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
	}

	/* Frame SUBSCRIBE/SEND numa sessão cujo token é o informado (ou sem token, se null) */
	private static Message<byte[]> frame(StompCommand comando, String destino, String tokenDaSessao) {
		StompHeaderAccessor accessor = StompHeaderAccessor.create(comando);
		accessor.setDestination(destino);
		Map<String, Object> sessao = new HashMap<>();
		if (tokenDaSessao != null) {
			sessao.put(AutenticacaoWebSocket.ATRIBUTO_TOKEN, tokenDaSessao);
		}
		accessor.setSessionAttributes(sessao);
		accessor.setLeaveMutable(true);
		return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
	}

	// ==================== CONNECT ====================

	@Test
	public void testConnectSemHeaderAuthorizationRecusa() {
		assertThrows(MessagingException.class, () -> autenticacao.preSend(connect(null), canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testConnectComEsquemaOuTokenVaziosRecusa() {
		assertThrows(MessagingException.class, () -> autenticacao.preSend(connect("Basic abc"), canal));
		assertThrows(MessagingException.class, () -> autenticacao.preSend(connect("Bearer   "), canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testConnectComTokenValidoGuardaTokenNaSessao() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.autenticar(TOKEN)).thenReturn(usuario);

		Message<?> recebido = autenticacao.preSend(connect("Bearer " + TOKEN), canal);

		verify(chatService).autenticar(TOKEN);
		StompHeaderAccessor accessor = StompHeaderAccessor.wrap(recebido);
		assertEquals(TOKEN,
				accessor.getSessionAttributes().get(AutenticacaoWebSocket.ATRIBUTO_TOKEN));
	}

	// ==================== SUBSCRIBE e SEND ====================

	@Test
	public void testSubscribeSemConexaoAutenticadaRecusa() {
		Message<byte[]> frame = frame(StompCommand.SUBSCRIBE, "/topic/chamado/5", null);

		assertThrows(MessagingException.class, () -> autenticacao.preSend(frame, canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testSendSemConexaoAutenticadaRecusa() {
		Message<byte[]> frame = frame(StompCommand.SEND, "/app/chamado/5/mensagens", null);

		assertThrows(MessagingException.class, () -> autenticacao.preSend(frame, canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testSubscribeRevalidaTokenDaSessao() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.autenticar(TOKEN)).thenReturn(usuario);

		autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/5", TOKEN), canal);

		verify(chatService).autenticar(TOKEN);
		verify(chatService).exigirAcessoAoChamado(5L, usuario);
	}

	@Test
	public void testSubscribeComSessaoSubstituidaRecusa() {
		when(chatService.autenticar(TOKEN)).thenThrow(new MessagingException("Sessão substituída"));

		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/5", TOKEN), canal));
		verify(chatService, never()).exigirAcessoAoChamado(any(), any());
	}

	@Test
	public void testSubscribeAChamadoNaoVisivelRecusa() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.autenticar(TOKEN)).thenReturn(usuario);
		doThrow(new MessagingException("Chamado não encontrado para a empresa logada."))
				.when(chatService).exigirAcessoAoChamado(eq(9L), any());

		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/9", TOKEN), canal));
	}

	@Test
	public void testSubscribeADestinoForaDoChamadoRecusa() {
		when(chatService.autenticar(TOKEN)).thenReturn(mock(Authentication.class));

		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/outra-coisa", TOKEN), canal));
		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/5/extra", TOKEN), canal));
		verify(chatService, never()).exigirAcessoAoChamado(any(), any());
	}

	@Test
	public void testSendPassaSemChecarDestinoDeAssinatura() {
		when(chatService.autenticar(TOKEN)).thenReturn(mock(Authentication.class));

		assertDoesNotThrow(() -> autenticacao.preSend(frame(StompCommand.SEND, "/app/chamado/5/mensagens", TOKEN), canal));
		verify(chatService, never()).exigirAcessoAoChamado(any(), any());
	}

	// ==================== Casos de borda (complemento) ====================

	@Test
	public void testConnectComTokenRecusadoPeloChatServiceEhRepassado() {
		/* Refresh, token vencido ou sessão substituída: o ChatService recusa e a conexão cai */
		when(chatService.autenticar("expirado")).thenThrow(new MessagingException("Token de acesso inválido."));

		MessagingException erro = assertThrows(MessagingException.class,
				() -> autenticacao.preSend(connect("Bearer expirado"), canal));

		assertEquals("Token de acesso inválido.", erro.getMessage());
	}

	@Test
	public void testConnectGuardaOUsuarioDaConexao() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.autenticar(TOKEN)).thenReturn(usuario);

		Message<?> recebido = autenticacao.preSend(connect("Bearer " + TOKEN), canal);

		assertSame(usuario, StompHeaderAccessor.wrap(recebido).getUser());
	}

	@Test
	public void testSubscribePassaOIdDoChamadoDoDestino() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.autenticar(TOKEN)).thenReturn(usuario);

		autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/42", TOKEN), canal);

		verify(chatService).exigirAcessoAoChamado(42L, usuario);
	}

	@Test
	public void testSubscribeSemTokenNaSessaoRecusa() {
		/* Sessão sem atributos: nenhum CONNECT autenticado aconteceu */
		StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
		accessor.setDestination("/topic/chamado/5");
		accessor.setSessionAttributes(null);
		accessor.setLeaveMutable(true);
		Message<byte[]> semSessao = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

		MessagingException erro = assertThrows(MessagingException.class, () -> autenticacao.preSend(semSessao, canal));

		assertTrue(erro.getMessage().contains("Conexão sem autenticação"));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testSendComTokenDeTipoErradoNaSessaoRecusa() {
		StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
		accessor.setDestination("/app/chamado/5/mensagens");
		Map<String, Object> sessao = new HashMap<>();
		sessao.put(AutenticacaoWebSocket.ATRIBUTO_TOKEN, 12345);
		accessor.setSessionAttributes(sessao);
		accessor.setLeaveMutable(true);
		Message<byte[]> frame = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

		assertThrows(MessagingException.class, () -> autenticacao.preSend(frame, canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testSendComSessaoSubstituidaRecusa() {
		/* Revalidação a cada SEND: um login novo derruba a conexão antiga na hora */
		when(chatService.autenticar(TOKEN)).thenThrow(new MessagingException("Sessão encerrada ou substituída."));

		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SEND, "/app/chamado/5/mensagens", TOKEN), canal));
	}

	@Test
	public void testSubscribeComIdNaoNumericoOuDestinoNuloRecusa() {
		when(chatService.autenticar(TOKEN)).thenReturn(mock(Authentication.class));

		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chamado/abc", TOKEN), canal));
		assertThrows(MessagingException.class,
				() -> autenticacao.preSend(frame(StompCommand.SUBSCRIBE, null, TOKEN), canal));
		verify(chatService, never()).exigirAcessoAoChamado(any(), any());
	}

	@Test
	public void testComandosSemChecagemPassam() {
		/* DISCONNECT, UNSUBSCRIBE etc. não exigem autenticação nem checagem de destino */
		Message<byte[]> desconectar = frame(StompCommand.DISCONNECT, null, null);
		Message<byte[]> desinscrever = frame(StompCommand.UNSUBSCRIBE, "/topic/qualquer", null);

		assertSame(desconectar, autenticacao.preSend(desconectar, canal));
		assertSame(desinscrever, autenticacao.preSend(desinscrever, canal));
		verifyNoInteractions(chatService);
	}

	@Test
	public void testMensagemSemCabecalhoStompPassaSemChecagem() {
		Message<String> bruta = MessageBuilder.withPayload("sem stomp").build();

		assertSame(bruta, autenticacao.preSend(bruta, canal));
		verifyNoInteractions(chatService);
	}
}
