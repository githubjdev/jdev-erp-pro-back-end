package br.com.jdeverp.pro.dto;

import jakarta.validation.constraints.NotBlank;

public class RefreshTokenDTO {

	@NotBlank(message = "Refresh token deve ser informado.")
	private String refreshToken;

	public String getRefreshToken() {
		return refreshToken;
	}

	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}
}
