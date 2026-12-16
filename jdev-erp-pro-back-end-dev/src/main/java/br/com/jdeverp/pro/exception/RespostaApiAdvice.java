package br.com.jdeverp.pro.exception;

import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import br.com.jdeverp.pro.dto.RespostaApi;

/**
 * Envelopa toda resposta de sucesso dos controllers em {@link RespostaApi}, para o front ler sempre {@code data} e {@code message}.
 *
 * Não envelopa: erros (status fora de 2xx, que já vêm como {@link ResponseApi}) e 204 No Content.
 * Texto puro (String) não passa por aqui: os controllers devolvem {@code RespostaApi.mensagem(...)}, e a mensagem vai em {@code message}.
 */
@RestControllerAdvice(basePackages = "br.com.jdeverp.pro.controller")
public class RespostaApiAdvice implements ResponseBodyAdvice<Object> {

	@Override
	public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
		/* Texto puro (String) não é envelopado: o conversor de texto não grava o envelope. Os controllers devolvem RespostaApi.mensagem(...). */
		ResolvableType tipo = ResolvableType.forMethodParameter(returnType);
		if (ResponseEntity.class.isAssignableFrom(tipo.toClass())) {
			tipo = tipo.getGeneric(0);
		}
		return tipo.toClass() != String.class;
	}

	@Override
	public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
			Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request,
			ServerHttpResponse response) {

		if (body instanceof RespostaApi<?> || body instanceof ResponseApi) {
			return body;
		}
		if (!(response instanceof ServletServerHttpResponse servlet)) {
			return body;
		}

		int status = servlet.getServletResponse().getStatus();
		if (status < 200 || status > 299 || status == 204) {
			return body;
		}

		if (body == null) {
			return RespostaApi.sucesso(null);
		}
		return RespostaApi.sucesso(body);
	}
}
