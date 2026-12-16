package br.com.jdeverp.pro.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.jdeverp.pro.dto.ChamadoDTO;
import br.com.jdeverp.pro.enums.StatusChamado;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.Chamado;
import br.com.jdeverp.pro.model.ChamadoStatusHistorico;
import br.com.jdeverp.pro.model.Usuario;
import br.com.jdeverp.pro.repository.ChamadoRepository;
import br.com.jdeverp.pro.repository.ChamadoStatusHistoricoRepository;
import br.com.jdeverp.pro.repository.UsuarioRepository;
import br.com.jdeverp.pro.util.DtoUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
@Transactional(readOnly = true)
public class ChamadoService {

	@Autowired /* Injeção de depência */
	private ChamadoRepository chamadoRepository;

	/*Posso escrever query customizadas e dinâmicas, mais complexas do que no Repository*/
	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private UsuarioLogadoService usuarioLogadoService;

	@Autowired
	private ChamadoStatusHistoricoRepository chamadoStatusHistoricoRepository;

	@Transactional
	public ChamadoDTO salvar(Chamado chamado) {
		chamado.setVersion(null);
		Long empresaId = usuarioLogadoService.getEmpresaIdLogada();
		if (chamadoRepository.existePorTitulo(chamado.getTitulo(), empresaId)) {
			throw new MsgApiException("Já existe um chamado com o mesmo título para a empresa logada.");
		}

		chamado.setEmpresa(usuarioLogadoService.getEmpresaLogada());
		/*Busca o usuário logado de novo: o do UsuarioLogadoService foi carregado fora desta sessão e o DTO precisa do nome dele*/
		Usuario logado = validarUsuario(usuarioLogadoService.getUsuarioLogado(), empresaId);
		chamado.setAbertoUser(logado);
		chamado.setDataAbertura(LocalDate.now());
		/*Todo chamado nasce em ABERTO (P19): o status que vier no request é ignorado*/
		chamado.setStatusChamado(StatusChamado.ABERTO);
		exigirAtendenteProprioSeRestrito(chamado.getAtendente());
		chamado.setAtendente(validarUsuario(chamado.getAtendente(), empresaId));
		chamado.setCliente(validarUsuario(chamado.getCliente(), empresaId));
		chamado.setFechadoUser(null);
		chamado.setDataFechamento(null);
		Chamado salvo = chamadoRepository.saveAndFlush(chamado);
		registrarHistorico(salvo, null, StatusChamado.ABERTO, null, logado);
		return converterParaDto(salvo);
	}

	@Transactional
	public ChamadoDTO atualizar(Chamado chamado) {
		if (chamado.getId() == null) {
			throw new MsgApiException("Id do chamado não informado para atualizar.");
		}

		Long empresaId = usuarioLogadoService.getEmpresaIdLogada();
		Chamado existente = chamadoRepository.buscarPorId(chamado.getId(), empresaId)
				.orElseThrow(() -> new MsgApiException("Chamado não encontrado para a empresa logada."));
		if (!podeVer(existente)) {
			throw new MsgApiException("Chamado não encontrado para a empresa logada.");
		}
		exigirAtendenteProprioSeRestrito(chamado.getAtendente());

		if (chamadoRepository.existePorTituloDiferenteId(chamado.getId(), chamado.getTitulo(), empresaId)) {
			throw new MsgApiException("Já existe outro chamado com o mesmo título para a empresa logada.");
		}

		ControleVersao.conferir(chamado.getVersion(), existente.getVersion());
		existente.setTitulo(chamado.getTitulo());
		existente.setDescricao(chamado.getDescricao());
		existente.setTipoChamado(chamado.getTipoChamado());
		existente.setPrioridadeChamado(chamado.getPrioridadeChamado());
		StatusChamado anterior = existente.getStatusChamado();
		/*Status nulo no request significa "não mudar"*/
		StatusChamado novo = chamado.getStatusChamado() == null ? anterior : chamado.getStatusChamado();
		boolean mudou = novo != null && novo != anterior;
		if (mudou && anterior != null && !anterior.podeIrPara(novo)) {
			throw new MsgApiException("Mudança de status não permitida: de "
					+ anterior.getDescricao() + " para " + novo.getDescricao() + ".");
		}

		String motivo = chamado.getMotivo() == null || chamado.getMotivo().isBlank() ? null : chamado.getMotivo().trim();
		if (mudou && motivoObrigatorio(anterior, novo) && motivo == null) {
			throw new MsgApiException(novo == StatusChamado.CANCELADO
					? "Informe o motivo do cancelamento do chamado."
					: "Informe o motivo da reabertura do chamado.");
		}

		Usuario logado = validarUsuario(usuarioLogadoService.getUsuarioLogado(), empresaId);
		existente.setStatusChamado(novo);
		/*Fechado: data e usuário são preenchidos pelo sistema (P19), nunca pelo request*/
		if (novo == StatusChamado.FECHADO) {
			if (mudou) {
				existente.setDataFechamento(LocalDate.now());
				existente.setFechadoUser(logado);
			}
		} else {
			existente.setDataFechamento(null);
			existente.setFechadoUser(null);
		}
		existente.setAtendente(validarUsuario(chamado.getAtendente(), empresaId));
		existente.setCliente(validarUsuario(chamado.getCliente(), empresaId));
		Chamado salvo = chamadoRepository.saveAndFlush(existente);
		if (mudou) {
			registrarHistorico(salvo, anterior, novo, motivo, logado);
		}
		return converterParaDto(salvo);
	}

	/*Cancelamento e reabertura (RESOLVIDO -> EM_ATENDIMENTO) exigem motivo (P19)*/
	private static boolean motivoObrigatorio(StatusChamado anterior, StatusChamado novo) {
		return novo == StatusChamado.CANCELADO || (anterior == StatusChamado.RESOLVIDO && novo == StatusChamado.EM_ATENDIMENTO);
	}

	private void registrarHistorico(Chamado chamado, StatusChamado anterior, StatusChamado novo, String motivo, Usuario usuario) {
		ChamadoStatusHistorico historico = new ChamadoStatusHistorico();
		historico.setChamado(chamado);
		historico.setStatusAnterior(anterior);
		historico.setStatusNovo(novo);
		historico.setUsuario(usuario);
		historico.setDataHora(LocalDateTime.now());
		historico.setMotivo(motivo);
		historico.setEmpresa(chamado.getEmpresa());
		chamadoStatusHistoricoRepository.saveAndFlush(historico);
	}

	private Usuario validarUsuario(Usuario usuario, Long empresaId) {
		if (usuario == null || usuario.getId() == null) {
			throw new MsgApiException("Cliente e atendente devem ser informados para o chamado.");
		}

		return usuarioRepository.buscarPorId(usuario.getId(), empresaId)
				.orElseThrow(() -> new MsgApiException("Usuário relacionado não encontrado para a empresa logada."));
	}

	public Optional<ChamadoDTO> buscarPorId(Long id, Long idEmpresa) {
		return chamadoRepository.buscarPorId(id, idEmpresa).filter(this::podeVer).map(this::converterParaDto);
	}

	/* Os métodos do service serão chamador pelo Controller */
	public List<ChamadoDTO> findAll(Long idEmpresa) {
		return converterListaParaDto(chamadoRepository.findAll(idEmpresa).stream().filter(this::podeVer).toList());
	}

	public List<ChamadoDTO> buscaPorTitulo(String titulo, Long idEmpresa) {
		return converterListaParaDto(
				chamadoRepository.buscaPorTitulo(titulo, idEmpresa).stream().filter(this::podeVer).toList());
	}

	/*Atendente (ROLE_ATENDENTE, sem ROLE_ADMIN) só enxerga, altera e cria chamados em que ele é o atendente.*/
	private boolean atendenteRestrito() {
		return usuarioLogadoService.possuiAlgumAcesso("ROLE_ATENDENTE") && !usuarioLogadoService.isAdmin();
	}

	private boolean podeVer(Chamado chamado) {
		return !atendenteRestrito()
				|| (chamado.getAtendente() != null
					&& usuarioLogadoService.isUsuarioLogado(chamado.getAtendente().getId()));
	}

	private void exigirAtendenteProprioSeRestrito(Usuario atendente) {
		if (atendenteRestrito() && (atendente == null
				|| !usuarioLogadoService.isUsuarioLogado(atendente.getId()))) {
			throw new MsgApiException("Atendente só pode abrir ou manter chamados atribuídos a ele mesmo.");
		}
	}

	public boolean existePorTitulo(String titulo, Long idEmpresa) {
		return chamadoRepository.existePorTitulo(titulo, idEmpresa);
	}

	public boolean existePorTituloDiferenteId(Long id, String titulo, Long idEmpresa) {
		return chamadoRepository.existePorTituloDiferenteId(id, titulo, idEmpresa);
	}

	@Transactional
	public void deleteById(Long id, Long idEmpresa) {
		if (atendenteRestrito()) {
			throw new MsgApiException("Atendente não pode excluir chamados.", HttpStatus.FORBIDDEN);
		}
		if (!chamadoRepository.existsById(id, idEmpresa)) {
			throw new MsgApiException("Chamado não encontrado ou já foi deletado.");
		}

		chamadoRepository.deleteById(id, idEmpresa);
	}

	private ChamadoDTO converterParaDto(Chamado chamado) {
		ChamadoDTO dto = new ChamadoDTO();
		dto.setId(chamado.getId());
		dto.setVersion(chamado.getVersion());
		dto.setTitulo(chamado.getTitulo());
		dto.setDescricao(chamado.getDescricao());
		dto.setTipoChamado(chamado.getTipoChamado());
		dto.setPrioridadeChamado(chamado.getPrioridadeChamado());
		dto.setStatusChamado(chamado.getStatusChamado());
		dto.setDataAbertura(chamado.getDataAbertura());
		dto.setDataFechamento(chamado.getDataFechamento());
		dto.setAbertoUserId(chamado.getAbertoUser().getId());
		dto.setAbertoUserNome(DtoUtil.nomeUsuario(chamado.getAbertoUser()));
		dto.setFechadoUserId(chamado.getFechadoUser() != null ? chamado.getFechadoUser().getId() : null);
		dto.setFechadoUserNome(DtoUtil.nomeUsuario(chamado.getFechadoUser()));
		dto.setAtendenteId(chamado.getAtendente().getId());
		dto.setAtendenteNome(DtoUtil.nomeUsuario(chamado.getAtendente()));
		dto.setClienteId(chamado.getCliente().getId());
		dto.setClienteNome(DtoUtil.nomeUsuario(chamado.getCliente()));
		dto.setEmpresaId(chamado.getEmpresa().getId());
		return dto;
	}

	private List<ChamadoDTO> converterListaParaDto(List<Chamado> chamados) {
		return chamados.stream().map(this::converterParaDto).toList();
	}

}
