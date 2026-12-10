package br.com.jdeverp.pro.controller;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import br.com.jdeverp.pro.dto.MensagemChatDTO;
import br.com.jdeverp.pro.dto.MensagemDTO;
import br.com.jdeverp.pro.service.ChatService;

/*Chat do chamado (WebSocket/STOMP). Envia para /app/chamado/{id}/mensagens e recebe em /topic/chamado/{id}.
 * A autorização está em AutenticacaoWebSocket (assinatura) e em ChatService.enviar (quem escreve).*/
@Controller
public class ChatController {

	@Autowired
	private ChatService chatService;

	@Autowired
	private SimpMessagingTemplate mensagens;

	@MessageMapping("/chamado/{idChamado}/mensagens")
	public void enviar(@DestinationVariable Long idChamado, @Payload MensagemChatDTO mensagem, Principal principal) {
		MensagemDTO salva = chatService.enviar(idChamado, mensagem.getConteudo(), (Authentication) principal);
		mensagens.convertAndSend("/topic/chamado/" + idChamado, salva);
	}
}
