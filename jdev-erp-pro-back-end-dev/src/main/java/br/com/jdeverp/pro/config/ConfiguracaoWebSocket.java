package br.com.jdeverp.pro.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import br.com.jdeverp.pro.security.AutenticacaoWebSocket;

/**
 * Chat do chamado por STOMP sobre WebSocket.
 *
 * <ul>
 * <li>Conexão: {@code /ws}. O handshake é público; quem autentica é o frame CONNECT, com o header
 * {@code Authorization: Bearer <token de acesso>}.</li>
 * <li>Assinar: {@code /topic/chamado/{id}}. Só quem pode ver o chamado.</li>
 * <li>Enviar: {@code /app/chamado/{id}/mensagens}. Só o atendente ou o cliente do chamado.</li>
 * </ul>
 * Mesmas origens do CORS (SecurityConfig). A autenticação é pelo header no CONNECT, não por cookie,
 * então um site de terceiros não consegue abrir a conexão em nome do usuário.
 */
@Configuration
@EnableWebSocketMessageBroker
public class ConfiguracaoWebSocket implements WebSocketMessageBrokerConfigurer {

	@Autowired
	private AutenticacaoWebSocket autenticacaoWebSocket;

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.enableSimpleBroker("/topic");
		registry.setApplicationDestinationPrefixes("/app");
	}

	@Override
	public void configureClientInboundChannel(ChannelRegistration registration) {
		registration.interceptors(autenticacaoWebSocket);
	}
}
