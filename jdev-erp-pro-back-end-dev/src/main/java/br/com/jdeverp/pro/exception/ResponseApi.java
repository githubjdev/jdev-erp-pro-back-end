package br.com.jdeverp.pro.exception;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Corpo de todo erro da API, no mesmo formato para todos os endpoints:
 * <ul>
 * <li>{@code success}: sempre {@code false} nos erros;</li>
 * <li>{@code message}: explicação para o usuário (sem detalhe técnico);</li>
 * <li>{@code data}: sempre {@code null} nos erros;</li>
 * <li>{@code errors}: {@code [{field, message}]} nas validações de campo, {@code []} nos demais;</li>
 * <li>{@code timestamp}: quando o erro ocorreu (mesmo valor de {@code localDateTime}, mantido por compatibilidade);</li>
 * <li>{@code status}, {@code error} e {@code path}: código HTTP, o motivo HTTP e a URL.</li>
 * </ul>
 *
 * @author jdeverp
 *
 */

public class ResponseApi {

	private Date localDateTime;
	private int status;
	private String error;
	private String message;
	private String path;
	private List<ErroCampo> errors;

	public ResponseApi(Date localDateTime, int status, String error, String message, String path) {
		this(localDateTime, status, error, message, path, new ArrayList<>());
	}

	public ResponseApi(Date localDateTime, int status, String error, String message, String path, List<ErroCampo> errors) {
		super();
		this.localDateTime = localDateTime;
		this.status = status;
		this.error = error;
		this.message = message;
		this.path = path;
		this.errors = errors != null ? errors : new ArrayList<>();
	}

	/** Erro nunca é sucesso. */
	public boolean isSuccess() {
		return false;
	}

	/** Erro não traz dados. */
	public Object getData() {
		return null;
	}

	public Date getTimestamp() {
		return localDateTime;
	}

	public Date getLocalDateTime() {
		return localDateTime;
	}

	public int getStatus() {
		return status;
	}

	public String getError() {
		return error;
	}

	public String getMessage() {
		return message;
	}

	public String getPath() {
		return path;
	}

	public List<ErroCampo> getErrors() {
		return errors;
	}

	/** Erro de um campo: o front marca o input com o nome {@code field}. */
	public static class ErroCampo {

		private final String field;
		private final String message;

		public ErroCampo(String field, String message) {
			this.field = field;
			this.message = message;
		}

		public String getField() {
			return field;
		}

		public String getMessage() {
			return message;
		}
	}

}
