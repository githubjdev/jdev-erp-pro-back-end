package br.com.jdeverp.pro.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/*Item recebido numa compra: quanto desse item chegou agora (pode ser parte do pedido)*/
@Getter
@Setter
public class ItemRecebimentoDTO {

	@NotNull(message = "Item do pedido deve ser informado")
	private Long itemId;

	@NotNull(message = "Quantidade recebida deve ser informada")
	@DecimalMin(value = "0.0001", message = "Quantidade recebida deve ser maior que zero")
	private Double quantidade;
}
