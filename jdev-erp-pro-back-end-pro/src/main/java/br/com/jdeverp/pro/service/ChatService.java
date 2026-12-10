package br.com.jdeverp.pro.service;

import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.MessagingException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import br.com.jdeverp.pro.dto.ChamadoDTO;
import br.com.jdeverp.pro.dto.MensagemDTO;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Chamado;
import br.com.jdeverp.pro.model.Mensagem;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.security.UsuarioAutenticado;
import io.jsonwebtoken.JwtException;

/**
 * Regras do chat do chamado para o WebSocket. Os services de chamado e mensagem leem o usuário
 * logado do {@link SecurityContextHolder}, que no WebSocket não existe: por isso cada chamada
 * roda dentro de {@link #comUsuario}.
 */
@Service
public class ChatService {

	@Autowired
	private JwtService jwtService;

	@Autowired
	private UsuarioDetailsService usuarioDetailsService;

	@Autowired
	private ChamadoService chamadoService;

	@Autowired
	private MensagemService mensagemService;

	/**
	 * Mesmas conferências do JwtFilter: token de acesso (não refresh), sessão mais recente, usuário e
	 * empresa liberados. Qualquer falha vira {@link MessagingException}, e a conexão ou o frame é recusado.
	 */
	public Authentication autenticar(String token) {
		try {
			String login = jwtService.extrairLogin(token);
			if (login == null || !JwtService.TIPO_ACESSO.equals(jwtService.extrairTipo(token))) {
				throw new JwtException("Token não é de acesso.");
			}
			usuarioDetailsService.existsByTokenParaUser(token);
			UserDetails detalhes = usuarioDetailsService.loadUserByUsername(login);
			UsuarioAutenticado principal = new UsuarioAutenticado((Usuario) detalhes);
			return new UsernamePasswordAuthenticationToken(principal, token, principal.getAuthorities());
		} catch (MsgApiException e) {
			throw new MessagingException(e.getMessage(), e);
		} catch (JwtException | IllegalArgumentException | AuthenticationException e) {
			throw new MessagingException("Token de acesso inválido.", e);
		}
	}

	/** Só quem pode ver o chamado pode assinar o canal dele (mesma regra de ChamadoService.buscarPorId). */
	public void exigirAcessoAoChamado(Long idChamado, Authentication usuario) {
		comUsuario(usuario, () -> {
			Optional<ChamadoDTO> chamado = chamadoService.buscarPorId(idChamado, empresaDe(usuario));
			if (chamado.isEmpty()) {
				throw new MessagingException("Chamado não encontrado para a empresa logada.");
			}
			return chamado;
		});
	}

	/**
	 * Grava a mensagem e devolve o DTO para o canal. Só o atendente ou o cliente do chamado escrevem.
	 */
	public MensagemDTO enviar(Long idChamado, String conteudo, Authentication usuario) {
		if (conteudo == null || conteudo.isBlank()) {
			throw new MsgApiException("Mensagem vazia não pode ser enviada.");
		}

		return comUsuario(usuario, () -> {
			ChamadoDTO chamado = chamadoService.buscarPorId(idChamado, empresaDe(usuario))
					.orElseThrow(() -> new MsgApiException("Chamado não encontrado para a empresa logada."));

			Long quem = ((UsuarioAutenticado) usuario.getPrincipal()).getUsuario().getId();
			if (!quem.equals(chamado.getAtendenteId()) && !quem.equals(chamado.getClienteId())) {
				throw new MsgApiException("Só o atendente e o cliente do chamado podem escrever nele.",
						HttpStatus.FORBIDDEN);
			}

			Chamado referencia = new Chamado();
			referencia.setId(idChamado);

			Mensagem mensagem = new Mensagem();
			mensagem.setConteudo(conteudo.trim());
			mensagem.setLida(false);
			mensagem.setChamado(referencia);
			mensagem.setAtendente(referenciaUsuario(chamado.getAtendenteId()));
			mensagem.setCliente(referenciaUsuario(chamado.getClienteId()));
			return mensagemService.salvar(mensagem);
		});
	}

	private static Usuario referenciaUsuario(Long id) {
		Usuario usuario = new Usuario();
		usuario.setId(id);
		return usuario;
	}

	private static Long empresaDe(Authentication usuario) {
		return ((UsuarioAutenticado) usuario.getPrincipal()).getUsuario().getEmpresa().getId();
	}

	/* Roda a ação com o usuário da conexão no SecurityContext, e devolve o contexto anterior ao terminar */
	private static <T> T comUsuario(Authentication usuario, Supplier<T> acao) {
		SecurityContext anterior = SecurityContextHolder.getContext();
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(usuario);
		SecurityContextHolder.setContext(contexto);
		try {
			return acao.get();
		} finally {
			SecurityContextHolder.setContext(anterior);
		}
	}
}
