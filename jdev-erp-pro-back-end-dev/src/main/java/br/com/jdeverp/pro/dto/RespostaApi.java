package br.com.jdeverp.pro.dto;

import java.util.Date;

/**
 * Envelope de toda resposta de sucesso da API. O conteúdo (DTO, lista, página, booleano, número)
 * vai dentro de {@code data}. Quando a operação só devolve uma mensagem (ex.: exclusão), ela vai em {@code message}.
 *
 * O envelope é aplicado pelo {@code exception/RespostaApiAdvice}: os controllers continuam devolvendo o conteúdo direto.
 * Os erros usam {@code exception/ResponseApi}, com o mesmo {@code success}, {@code message}, {@code data} e {@code timestamp}.
 */
public class RespostaApi<T> {

	private final boolean success = true;
	private final String message;
	private final T data;
	private final Date timestamp;

	private RespostaApi(String message, T data) {
		this.message = message;
		this.data = data;
		this.timestamp = new Date();
	}

	/** Sucesso com dados. */
	public static <T> RespostaApi<T> sucesso(T data) {
		return new RespostaApi<>(null, data);
	}

	/** Sucesso só com mensagem (ex.: "Categoria deletada com sucesso."). */
	public static <T> RespostaApi<T> mensagem(String texto) {
		return new RespostaApi<>(texto, null);
	}

	public boolean isSuccess() {
		return success;
	}

	public String getMessage() {
		return message;
	}

	public T getData() {
		return data;
	}

	public Date getTimestamp() {
		return timestamp;
	}
}
