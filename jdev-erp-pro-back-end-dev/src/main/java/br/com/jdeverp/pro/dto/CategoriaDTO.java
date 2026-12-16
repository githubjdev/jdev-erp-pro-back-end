package br.com.jdeverp.pro.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoriaDTO {

	private Long id;

	private Long version;
	private String nome;
	private Long empresaId;

}
