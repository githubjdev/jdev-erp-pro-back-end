package br.com.jdeverp.pro.service;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import br.com.jdeverp.pro.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Tokens JWT da sessão. Há dois tipos, na claim {@code type}:
 * <ul>
 * <li>{@link #TIPO_ACESSO}: vai no header {@code Authorization}. Vida curta (padrão 15 min).</li>
 * <li>{@link #TIPO_REFRESH}: só serve para pedir um novo par em {@code /api/usuario/refresh}. Vida longa (padrão 7 dias).</li>
 * </ul>
 * Os dois ficam gravados no usuário ({@code token_sessao} e {@code refresh_token}), então só vale a sessão mais recente.
 */
@Service
public class JwtService {

	public static final String TIPO_ACESSO = "access";
	public static final String TIPO_REFRESH = "refresh";

	@Value("${jwt.secret}")
	private String secret;

	@Value("${jwt.access-expiration:900000}")
	private Long accessExpiration;

	@Value("${jwt.refresh-expiration:604800000}")
	private Long refreshExpiration;

	/**
	 * Retorna a chave secreta para assinatura do token JWT.
	 *
	 * @return A chave secreta.
	 */
	private SecretKey getKey() {
		return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.ISO_8859_1));
	}

	/**
	 * Extrai as claims (informações) do token JWT.
	 *
	 * @param token O token JWT.
	 * @return As claims extraídas do token.
	 */
	public Claims extrairClaims(String token) {
		return Jwts.parser()
				   .verifyWith(getKey())
				   .build()
				   .parseSignedClaims(token)
				   .getPayload();
	}
	
	/**
	 * Gera um token JWT para o usuário fornecido.
	 *
	 * @param usuario O usuário para o qual o token será gerado.
	 * @return O token JWT gerado.
	 */
	public String gerarToken(Usuario usuario) {
		return gerar(usuario, TIPO_ACESSO, accessExpiration);
	}

	/**
	 * Gera o refresh token: só serve para renovar o par de tokens, não para acessar a API.
	 */
	public String gerarRefreshToken(Usuario usuario) {
		return gerar(usuario, TIPO_REFRESH, refreshExpiration);
	}

	private String gerar(Usuario usuario, String tipo, Long validadeMs) {
		return Jwts.builder()
				   .id(UUID.randomUUID().toString())
				   .subject(usuario.getLogin())
				   .claim("usuarioId", usuario.getId())
				   .claim("empresaId", usuario.getEmpresa().getId())
				   .claim("login", usuario.getLogin())
				   .claim("type", tipo)
				   .issuedAt(new Date())
				   .expiration(new Date(System.currentTimeMillis() + validadeMs))
				   .signWith(getKey())
				   .compact();
	}

	/**
	 * Tipo do token. Sem a claim type (token emitido antes do refresh token), vale como de acesso.
	 */
	public String extrairTipo(String token) {
		String tipo = extrairClaims(token).get("type", String.class);
		return tipo == null ? TIPO_ACESSO : tipo;
	}
	
	/**
	 * Extrai o ID do empresaId do token JWT.
	 *
	 * @return O ID do empresaId.
	 */
	public Long extrairEmpresaId(){
		
		Claims claims = extrairClaims(getToken());
		
		return claims.get("empresaId", Long.class);
		
	}
	
	
	/**
	 * Extrai o ID do empresaId do token JWT.
	 *
	 * @return O ID do empresaId.
	 */
	public Long extrairEmpresaId(String token){
		
		Claims claims = extrairClaims(token);
		
		return claims.get("empresaId", Long.class);
		
	}
	
	public Long extrairUsuarioId(String token){
		
		Claims claims = extrairClaims(token);
		
		return claims.get("usuarioId", Long.class);
		
	}
	
	/**
	 * Extrai o ID do usuário do token JWT.
	 *
	 * @return O ID do usuário.
	 */
	public Long extrairUsuarioId(){
		
		Claims claims = extrairClaims(getToken());
		
		return claims.get("usuarioId", Long.class);
		
	}
	
	
	/**
	 * Lê o login (subject) do token, conferindo assinatura e validade.
	 *
	 * @throws io.jsonwebtoken.ExpiredJwtException token vencido.
	 * @throws io.jsonwebtoken.JwtException        token mal formado ou com
	 *                                             assinatura que não confere.
	 * @throws IllegalArgumentException            token vazio.
	 */
	public String extrairLogin(String token) {
		return extrairClaims(token).getSubject();
	}


	private String getToken() {
		return (String) SecurityContextHolder.getContext().getAuthentication().getCredentials();
	}
	

}
