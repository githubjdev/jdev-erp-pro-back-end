package br.com.jdeverp.pro.dto;

public class TokenDTO {

	private String token;
	private String refreshToken;

	public TokenDTO(String token, String refreshToken) {
		this.token = token;
		this.refreshToken = refreshToken;
	}

	/* Token de acesso (curto) para o header Authorization */
	public String getToken() {
		return token;
	}

	/* Usado só em /api/usuario/refresh para renovar o par */
	public String getRefreshToken() {
		return refreshToken;
	}

}
