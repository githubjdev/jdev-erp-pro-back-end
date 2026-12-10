package br.com.jdeverp.pro.dto;

/* Payload que o cliente envia no chat: só o texto. Chamado, autor e empresa vêm da conexão e do destino. */
public class MensagemChatDTO {

	private String conteudo;

	public String getConteudo() {
		return conteudo;
	}

	public void setConteudo(String conteudo) {
		this.conteudo = conteudo;
	}
}
