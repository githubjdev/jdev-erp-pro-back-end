package br.com.jdeverp.pro.security;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import br.com.jdeverp.pro.service.ChatService;

/**
 * Autentica e autoriza os frames STOMP. Nada passa sem isto:
 * <ul>
 * <li>CONNECT: o token de acesso do header {@code Authorization} vira o usuário da conexão. Sem token
 * válido, a conexão é recusada.</li>
 * <li>SUBSCRIBE e SEND: o token da sessão é checado de novo (sessão substituída, usuário ou empresa
 * bloqueados). Um SUBSCRIBE a {@code /topic/chamado/{id}} exige que o chamado possa ser visto.</li>
 * <li>Qualquer outro destino é recusado.</li>
 * </ul>
 */
@Component
public class AutenticacaoWebSocket implements ChannelInterceptor {

	static final String ATRIBUTO_TOKEN = "token-acesso";
	private static final Pattern DESTINO_CHAMADO = Pattern.compile("^/topic/chamado/(\\d+)$");

	@Autowired
	private ChatService chatService;

	@Override
	public Message<?> preSend(Message<?> message, MessageChannel channel) {
		StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
		if (accessor == null || accessor.getCommand() == null) {
			return message;
		}

		StompCommand comando = accessor.getCommand();
		if (comando == StompCommand.CONNECT) {
			String token = tokenDoHeader(accessor);
			Authentication usuario = chatService.autenticar(token);
			accessor.setUser(usuario);
			accessor.getSessionAttributes().put(ATRIBUTO_TOKEN, token);
		} else if (comando == StompCommand.SUBSCRIBE || comando == StompCommand.SEND) {
			Object token = accessor.getSessionAttributes() == null ? null
					: accessor.getSessionAttributes().get(ATRIBUTO_TOKEN);
			if (!(token instanceof String tokenSessao)) {
				throw new MessagingException("Conexão sem autenticação. Envie o token no CONNECT.");
			}
			/* Revalida a cada frame: sessão substituída ou bloqueio valem na hora */
			Authentication usuario = chatService.autenticar(tokenSessao);
			accessor.setUser(usuario);

			if (comando == StompCommand.SUBSCRIBE) {
				chatService.exigirAcessoAoChamado(idDoDestino(accessor.getDestination()), usuario);
			}
		}
		return message;
	}

	private static String tokenDoHeader(StompHeaderAccessor accessor) {
		String cabecalho = accessor.getFirstNativeHeader("Authorization");
		if (cabecalho == null || !cabecalho.startsWith("Bearer ") || cabecalho.substring(7).isBlank()) {
			throw new MessagingException("Conexão sem token. Envie Authorization: Bearer <token> no CONNECT.");
		}
		return cabecalho.substring(7);
	}

	private static Long idDoDestino(String destino) {
		Matcher casa = destino == null ? null : DESTINO_CHAMADO.matcher(destino);
		if (casa == null || !casa.matches()) {
			throw new MessagingException("Destino não permitido: " + destino);
		}
		return Long.valueOf(casa.group(1));
	}
}
