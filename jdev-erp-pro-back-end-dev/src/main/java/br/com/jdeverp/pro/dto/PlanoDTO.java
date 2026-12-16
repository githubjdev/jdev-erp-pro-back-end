package br.com.jdeverp.pro.dto;

import java.math.BigDecimal;

import br.com.jdeverp.pro.enums.TipoPlano;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlanoDTO {

	private Long id;

	private Long version;
	private String nome;
	private String descricao;
	private Boolean ativo;
	private BigDecimal valorMensal;
	private Integer limiteUsuario;
	private Integer limiteCliente;
	private TipoPlano tipoPlano;

}
