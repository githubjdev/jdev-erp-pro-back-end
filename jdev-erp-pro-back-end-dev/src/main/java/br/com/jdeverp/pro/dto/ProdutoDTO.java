package br.com.jdeverp.pro.dto;

import java.math.BigDecimal;

import br.com.jdeverp.pro.enums.UnidadeMedida;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProdutoDTO {

	private Long id;

	private Long version;
	private String nome;
	private String descricao;
	private String imagem;
	private BigDecimal preco;
	private BigDecimal precoCusto;
	private Double estoque;
	private Double estoqueMinimo;
	/* Calculado no service: estoque <= estoque mínimo. Só leitura. */
	private Boolean estoqueBaixo;
	private String sku;
	private String codigoBarra;
	private UnidadeMedida unidadeMedida;
	private Long categoriaId;
	private String categoriaNome;
	private Long empresaId;

}
