package br.com.jdeverp.pro.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import br.com.jdeverp.pro.exception.MsgApiException;

public class TestControleVersao {

	@Test
	public void testSemVersaoRecusadaComoRequisicaoInvalida() {
		MsgApiException erro = assertThrows(MsgApiException.class, () -> ControleVersao.conferir(null, 0L));
		assertEquals(HttpStatus.BAD_REQUEST, erro.getStatus());
		assertEquals(ControleVersao.MENSAGEM_SEM_VERSAO, erro.getMessage());
	}

	@Test
	public void testVersaoIgualAtualPassa() {
		assertDoesNotThrow(() -> ControleVersao.conferir(3L, 3L));
	}

	@Test
	public void testVersaoAntigaRecusadaComConflito() {
		MsgApiException erro = assertThrows(MsgApiException.class, () -> ControleVersao.conferir(2L, 3L));
		assertEquals(HttpStatus.CONFLICT, erro.getStatus());
		assertEquals(ControleVersao.MENSAGEM, erro.getMessage());
	}
}
