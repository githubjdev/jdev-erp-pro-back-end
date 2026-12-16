package br.com.jdeverp.pro.dto;

import lombok.Getter;
import lombok.Setter;

/* Corpo opcional da mudança de status. O motivo é obrigatório só para cancelar (pedido) e para cancelar ou reabrir (chamado). */
@Getter
@Setter
public class MotivoStatusDTO {

	private String motivo;
}
