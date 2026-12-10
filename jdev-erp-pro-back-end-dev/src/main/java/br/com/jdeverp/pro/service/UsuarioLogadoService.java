package br.com.jdeverp.pro.service;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import br.com.jdeverp.pro.model.Empresa;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.security.UsuarioAutenticado;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class UsuarioLogadoService {

	@PersistenceContext
	private EntityManager entityManager;

	/**
	 * Limite de usuários do plano da empresa (null = sem limite). Lê no banco: a empresa
	 * logada vem detached do contexto de segurança e o plano é LAZY.
	 */
	public java.util.Optional<Integer> limiteUsuarioDoPlano(Long empresaId) {
		return entityManager.createQuery(
				"select p.limiteUsuario from Empresa e join e.plano p where e.id = :idEmpresa", Integer.class)
				.setParameter("idEmpresa", empresaId)
				.getResultStream().findFirst();
	}

	/** Limite de clientes/funcionários do plano da empresa (vazio = sem limite). */
	public java.util.Optional<Integer> limiteClienteDoPlano(Long empresaId) {
		return entityManager.createQuery(
				"select p.limiteCliente from Empresa e join e.plano p where e.id = :idEmpresa", Integer.class)
				.setParameter("idEmpresa", empresaId)
				.getResultStream().findFirst();
	}

	public UsuarioAutenticado getUsuarioAutenticado() {
		return (UsuarioAutenticado) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
	}

	public Usuario getUsuarioLogado() {
		return getUsuarioAutenticado().getUsuario();
	}

	public Empresa getEmpresaLogada() {
		return getUsuarioLogado().getEmpresa();
	}

	public Long getEmpresaIdLogada() {
		return getEmpresaLogada().getId();
	}
	
	
	public Long getUsuarioLogadoId() {
		return getUsuarioLogado().getId();
	}
	
	public boolean isAdmin() {
		return getUsuarioLogado().idAdmin();
	}

	/**
	 * Se o usuário logado tem o acesso (role) informado. As roles vêm carregadas
	 * com o usuário no JwtFilter (Usuario.acessos é EAGER).
	 */
	public boolean possuiAcesso(Long roleId) {
		return roleId != null && getUsuarioLogado().getAcessos().stream().anyMatch(role -> roleId.equals(role.getId()));
	}

	/** Se o usuário logado tem pelo menos um dos acessos informados (ex.: ROLE_ADMIN). */
	public boolean possuiAlgumAcesso(String... acessos) {
		java.util.Set<String> desejados = java.util.Set.of(acessos);
		return getUsuarioLogado().getAcessos().stream().anyMatch(role -> desejados.contains(role.getAcesso()));
	}

	/** Se o id é o do próprio usuário logado. */
	public boolean isUsuarioLogado(Long usuarioId) {
		return usuarioId != null && usuarioId.equals(getUsuarioLogadoId());
	}

}
