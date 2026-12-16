package br.com.jdeverp.pro.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;

import br.com.jdeverp.pro.dto.MensagemChatDTO;
import br.com.jdeverp.pro.dto.MensagemDTO;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.service.ChatService;

/* Teste unitário do ChatController: a ponte entre o frame STOMP e o ChatService. O transporte real fica para o teste de protocolo. */
@ExtendWith(MockitoExtension.class)
public class TestChatController {

	@Mock
	private ChatService chatService;

	@Mock
	private SimpMessagingTemplate mensagens;

	@InjectMocks
	private ChatController controller;

	private static MensagemChatDTO payload(String conteudo) {
		MensagemChatDTO dto = new MensagemChatDTO();
		dto.setConteudo(conteudo);
		return dto;
	}

	@Test
	public void testEnviarPassaConteudoEUsuarioDaConexaoAoService() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.enviar(5L, "A impressora voltou?", usuario)).thenReturn(new MensagemDTO());

		controller.enviar(5L, payload("A impressora voltou?"), usuario);

		verify(chatService).enviar(5L, "A impressora voltou?", usuario);
	}

	@Test
	public void testEnviarPublicaNoTopicoDoChamadoOQueFoiGravado() {
		Authentication usuario = mock(Authentication.class);
		MensagemDTO salva = new MensagemDTO();
		salva.setId(77L);
		when(chatService.enviar(5L, "oi", usuario)).thenReturn(salva);

		controller.enviar(5L, payload("oi"), usuario);

		verify(mensagens).convertAndSend("/topic/chamado/5", salva);
	}

	@Test
	public void testEnviarComIdDeOutroChamadoPublicaNoTopicoDele() {
		Authentication usuario = mock(Authentication.class);
		MensagemDTO salva = new MensagemDTO();
		when(chatService.enviar(123L, "x", usuario)).thenReturn(salva);

		controller.enviar(123L, payload("x"), usuario);

		verify(mensagens).convertAndSend("/topic/chamado/123", salva);
	}

	@Test
	public void testEnviarRecusadoPeloServiceNaoPublica() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.enviar(5L, "oi", usuario)).thenThrow(new MsgApiException("Mensagem vazia não pode ser enviada."));

		MsgApiException erro = assertThrows(MsgApiException.class,
				() -> controller.enviar(5L, payload("oi"), usuario));

		assertEquals("Mensagem vazia não pode ser enviada.", erro.getMessage());
		verifyNoInteractions(mensagens);
	}

	@Test
	public void testEnviarSemPermissaoDoChatServiceNaoPublica() {
		Authentication usuario = mock(Authentication.class);
		when(chatService.enviar(5L, "oi", usuario))
				.thenThrow(new MessagingException("Chamado não encontrado para a empresa logada."));

		assertThrows(MessagingException.class, () -> controller.enviar(5L, payload("oi"), usuario));

		verifyNoInteractions(mensagens);
	}
}
