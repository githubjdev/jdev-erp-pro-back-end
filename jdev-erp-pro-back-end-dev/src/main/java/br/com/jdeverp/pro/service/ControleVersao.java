package br.com.jdeverp.pro.service;

import org.springframework.http.HttpStatus;

import br.com.jdeverp.pro.exception.MsgApiException;

/**
 * Controle otimista (@Version) das atualizações. A API devolve o campo version nas respostas e a tela
 * o devolve na atualização (sem mostrar ao usuário). Sem version, a atualização é recusada com 400;
 * com version diferente da atual, com 409 (o registro foi alterado depois da leitura).
 */
public final class ControleVersao {

	public static final String MENSAGEM = "Este registro foi alterado por outra operação. Consulte os dados novamente e salve de novo.";
	public static final String MENSAGEM_SEM_VERSAO = "Informe o campo version: a versão do registro que foi lida na consulta.";

	private ControleVersao() {
	}

	public static void conferir(Long versaoEnviada, Long versaoAtual) {
		if (versaoEnviada == null) {
			throw new MsgApiException(MENSAGEM_SEM_VERSAO);
		}
		if (!versaoEnviada.equals(versaoAtual)) {
			throw new MsgApiException(MENSAGEM, HttpStatus.CONFLICT);
		}
	}
}
