package br.com.jdeverp.pro.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

/*Recebimento de uma compra paga, em partes ou de uma vez: lista de itens com a quantidade que chegou agora*/
@Getter
@Setter
public class RecebimentoCompraDTO {

	@NotEmpty(message = "Informe pelo menos um item recebido")
	@Valid
	private List<ItemRecebimentoDTO> itens;
}
