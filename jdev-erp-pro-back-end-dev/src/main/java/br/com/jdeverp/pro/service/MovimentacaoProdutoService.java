package br.com.jdeverp.pro.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.jdeverp.pro.dto.MovimentacaoProdutoDTO;
import br.com.jdeverp.pro.enums.TipoMovimentacaoProduto;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.MovimentacaoProduto;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.model.Produto;
import br.com.jdeverp.pro.repository.MovimentacaoProdutoRepository;
import br.com.jdeverp.pro.repository.PedidoRepository;
import br.com.jdeverp.pro.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/*O QUE É O SERVICE
 * Dentro do service vc pode criar infinitos métodos, gerar grafico, api de pagamento, gerar relatorio e etc*/

@Service
@Transactional(readOnly = true)
public class MovimentacaoProdutoService {

	@Autowired /* Injeção de dependência */
	private MovimentacaoProdutoRepository movimentacaoProdutoRepository;

	/*Posso escrever query customizadas e dinâmicas, mais complexas do que no Repository*/
	@PersistenceContext
	private EntityManager entityManager;

	@Autowired
	private ProdutoRepository produtoRepository;

	@Autowired
	private PedidoRepository pedidoRepository;

	@Autowired
	private UsuarioLogadoService usuarioLogadoService;

	@Transactional
	public MovimentacaoProdutoDTO salvar(MovimentacaoProduto movimentacaoProduto) {
		Long empresaId = usuarioLogadoService.getEmpresaIdLogada();

		if (movimentacaoProduto.getDataMovimento() == null) {
			movimentacaoProduto.setDataMovimento(LocalDate.now());
		}
		movimentacaoProduto.setEmpresa(usuarioLogadoService.getEmpresaLogada());

		if (movimentacaoProduto.getTipoMovimentacaoProduto() == TipoMovimentacaoProduto.CANCELAMENTO) {
			return converterParaDto(movimentacaoProdutoRepository.saveAndFlush(cancelar(movimentacaoProduto, empresaId)));
		}
		if (movimentacaoProduto.getMovimentacaoCancelada() != null) {
			throw new MsgApiException("Só o tipo CANCELAMENTO pode apontar para outra movimentação.");
		}

		movimentacaoProduto.setProduto(validarProduto(movimentacaoProduto.getProduto(), empresaId));
		movimentacaoProduto.setPedido(validarPedido(movimentacaoProduto.getPedido(), empresaId));
		ajustarEstoque(movimentacaoProduto.getProduto(), movimentacaoProduto.getTipoMovimentacaoProduto(), movimentacaoProduto.getQuantidade(), empresaId);
		return converterParaDto(movimentacaoProdutoRepository.saveAndFlush(movimentacaoProduto));
	}

	/**
	 * Cancelamento (regra 118): estorna uma movimentação já lançada. O efeito é o contrário do original, com a
	 * mesma quantidade, produto e valor. Não vale para movimentação de pedido (ela se desfaz pelo status do pedido),
	 * nem para outro cancelamento, nem para a que já foi cancelada.
	 */
	private MovimentacaoProduto cancelar(MovimentacaoProduto cancelamento, Long empresaId) {
		if (cancelamento.getMovimentacaoCancelada() == null || cancelamento.getMovimentacaoCancelada().getId() == null) {
			throw new MsgApiException("Informe a movimentação a cancelar.");
		}
		Long idOriginal = cancelamento.getMovimentacaoCancelada().getId();
		MovimentacaoProduto original = movimentacaoProdutoRepository.buscarPorId(idOriginal, empresaId)
				.orElseThrow(() -> new MsgApiException("Movimentação a cancelar não encontrada para a empresa logada."));

		if (original.getTipoMovimentacaoProduto() == TipoMovimentacaoProduto.CANCELAMENTO) {
			throw new MsgApiException("Um cancelamento não pode ser cancelado.");
		}
		if (original.getPedido() != null) {
			throw new MsgApiException("Movimentação de pedido não se cancela avulsa: ela se desfaz pela mudança de status do pedido.");
		}
		if (movimentacaoProdutoRepository.totalCancelamentosDe(idOriginal, empresaId) > 0) {
			throw new MsgApiException("Movimentação já foi cancelada.");
		}

		Produto produto = original.getProduto();
		double quantidade = original.getQuantidade();
		/* Efeito contrário ao do original: o que entrou sai, o que saiu volta, e reserva vira liberação e vice-versa */
		aplicarAjuste(produto, -EstoquePedidoService.delta(original.getTipoMovimentacaoProduto(), quantidade),
				-reservaDe(original.getTipoMovimentacaoProduto(), quantidade), quantidade, empresaId);

		cancelamento.setMovimentacaoCancelada(original);
		cancelamento.setProduto(produto);
		cancelamento.setPedido(null);
		cancelamento.setQuantidade(quantidade);
		cancelamento.setValor(original.getValor());
		return cancelamento;
	}

	/*Movimentação de estoque é imutável (decisão de 2026-12-10): corrige-se com um lançamento de sentido contrário, nunca editando*/
	@Transactional
	public MovimentacaoProdutoDTO atualizar(MovimentacaoProduto movimentacaoProduto) {
		throw new MsgApiException(MENSAGEM_IMUTAVEL);
	}

	private Produto validarProduto(Produto produto, Long empresaId) {
		if (produto == null || produto.getId() == null) {
			throw new MsgApiException("Produto deve ser informado para a movimentação.");
		}

		return produtoRepository.buscarPorId(produto.getId(), empresaId)
				.orElseThrow(() -> new MsgApiException("Produto não encontrado para a empresa logada."));
	}

	/*Pedido é opcional: pode ser movimentação de perda, extravio, descarte e não ter ligação com pedido*/
	private Pedido validarPedido(Pedido pedido, Long empresaId) {
		if (pedido == null || pedido.getId() == null) {
			return null;
		}

		return pedidoRepository.buscarPorId(pedido.getId(), empresaId)
				.orElseThrow(() -> new MsgApiException("Pedido não encontrado para a empresa logada."));
	}

	public List<MovimentacaoProdutoDTO> findAll(Long idEmpresa) {

		return converterListaParaDto(movimentacaoProdutoRepository.findAll(idEmpresa));
	}

	public List<MovimentacaoProdutoDTO> buscaPorNome(String nome, Long idEmpresa) {
		return converterListaParaDto(movimentacaoProdutoRepository.buscaPorNome(nome, idEmpresa));
	}

	public boolean existePorNome(String nome, Long idEmpresa) {
		return movimentacaoProdutoRepository.existePorNome(nome, idEmpresa);
	}

	public boolean existePorNomeDiferenteId(Long id, String nome, Long idEmpresa) {
		return movimentacaoProdutoRepository.existePorNomeDiferenteId(id, nome, idEmpresa);
	}

	/*Exclusão de movimentação recusada: movimento de estoque é imutável*/
	@Transactional
	public void deleteById(Long id, Long idEmpresa) {
		throw new MsgApiException(MENSAGEM_IMUTAVEL);
	}

	/*Exclusão em lote bloqueada: apagaria registros que já mexeram no estoque e nos totais do pedido sem desfazer o efeito. Exclua um por vez.*/
	private void bloquearExclusaoEmLote() {
		throw new MsgApiException("Exclusão em lote de movimentações de estoque não é permitida. Exclua um registro por vez.");
	}

	@Transactional
	public long deleteAll(Long empresaID) {
		bloquearExclusaoEmLote();

		if (movimentacaoProdutoRepository.total(empresaID) == 0) {
			throw new MsgApiException("Nenhuma movimentação de produto encontrada para deletar ou todas já foram deletadas.");
		}

		return movimentacaoProdutoRepository.deleteAll(empresaID);
	}

	@Transactional
	public void deletarAllById(Iterable<Long> ids, Long empresaId) {
		bloquearExclusaoEmLote();

		List<Long> encontrados = movimentacaoProdutoRepository.buscarPorIds(ids, empresaId).stream().map(MovimentacaoProduto::getId).toList();
		List<Long> naoEncontrados = new ArrayList<>();
		ids.forEach(id -> {
			if (!encontrados.contains(id)) {
				naoEncontrados.add(id);
			}
		});

		if (encontrados.isEmpty() && naoEncontrados.isEmpty()) {
			throw new MsgApiException("Nenhum registro informado para deletar.");
		}

		if (!naoEncontrados.isEmpty()) {
			throw new MsgApiException("Movimentações de produto não encontradas ou já deletadas: " + naoEncontrados);
		}

		movimentacaoProdutoRepository.deletarAllById(ids, empresaId);
	}

	public List<MovimentacaoProdutoDTO> buscarPorIds(Iterable<Long> ids, Long empresaId) {
		return converterListaParaDto(movimentacaoProdutoRepository.buscarPorIds(ids, empresaId));
	}

	public boolean existsById(Long id, Long empresaId) {
		return movimentacaoProdutoRepository.existsById(id, empresaId);
	}

	public List<MovimentacaoProdutoDTO> listar(Long empresaId) {
		return converterListaParaDto(movimentacaoProdutoRepository.listar(empresaId));
	}

	public Optional<MovimentacaoProdutoDTO> buscarPorId(Long id, Long empresaId) {
		return movimentacaoProdutoRepository.buscarPorId(id, empresaId).map(this::converterParaDto);
	}

	public long total(Long empresaId) {
		return movimentacaoProdutoRepository.total(empresaId);
	}

	public Page<MovimentacaoProdutoDTO> listarPaginado(Long empresaId, Pageable pageable) {
		return movimentacaoProdutoRepository.listarPaginado(empresaId, pageable).map(this::converterParaDto);
	}

	// ====================Métodos específicos para Pedido====================

	public List<MovimentacaoProdutoDTO> findAllByPedido(Long idPedido, Long idEmpresa) {
		return converterListaParaDto(movimentacaoProdutoRepository.findAllByPedido(idPedido, idEmpresa));
	}

	public List<MovimentacaoProdutoDTO> buscaPorNomeByPedido(String nome, Long idPedido, Long idEmpresa) {
		return converterListaParaDto(movimentacaoProdutoRepository.buscaPorNomeByPedido(nome, idPedido, idEmpresa));
	}

	public boolean existePorNomeByPedido(String nome, Long idPedido, Long idEmpresa) {
		return movimentacaoProdutoRepository.existePorNomeByPedido(nome, idPedido, idEmpresa);
	}

	public boolean existePorNomeDiferenteIdByPedido(Long id, String nome, Long idPedido, Long idEmpresa) {
		return movimentacaoProdutoRepository.existePorNomeDiferenteIdByPedido(id, nome, idPedido, idEmpresa);
	}

	/*Exclusão de movimentação de pedido recusada: o estoque do pedido é desfeito pelo status (estorno), não por exclusão*/
	@Transactional
	public void deleteByIdAndPedido(Long id, Long idPedido, Long idEmpresa) {
		throw new MsgApiException(MENSAGEM_IMUTAVEL);
	}

	/*Mensagem da recusa de edição e exclusão: a correção é um lançamento novo de sentido contrário*/
	private static final String MENSAGEM_IMUTAVEL = "Movimentação de estoque é imutável e não pode ser editada nem excluída. "
			+ "Para corrigir, lance outra movimentação de sentido contrário (ex.: SAIDA_AJUSTE para desfazer uma ENTRADA_AJUSTE).";

	/**
	 * Aplica no estoque do produto o efeito de uma movimentação nova.
	 * Entrada soma e saída subtrai do físico. RESERVA_ESTOQUE põe parte do físico em reserva (não sai do físico);
	 * LIBERACAO_RESERVA devolve a reserva ao disponível. O físico nunca fica abaixo do reservado, e a reserva nunca fica negativa.
	 * Produto lido com lock.
	 */
	private void ajustarEstoque(Produto produto, TipoMovimentacaoProduto tipo, Double quantidade, Long empresaId) {
		if (produto == null || quantidade == null) {
			return;
		}
		aplicarAjuste(produto, EstoquePedidoService.delta(tipo, quantidade), reservaDe(tipo, quantidade), quantidade, empresaId);
	}

	/* Reserva que o tipo põe (positiva) ou tira (negativa) do estoque reservado */
	private static double reservaDe(TipoMovimentacaoProduto tipo, double quantidade) {
		return tipo == TipoMovimentacaoProduto.RESERVA_ESTOQUE ? quantidade
				: tipo == TipoMovimentacaoProduto.LIBERACAO_RESERVA ? -quantidade : 0d;
	}

	/* Mesmas travas para lançamento novo e para cancelamento: físico nunca abaixo do reservado, reserva nunca negativa */
	private void aplicarAjuste(Produto produto, double diferenca, double reserva, double quantidade, Long empresaId) {
		if (diferenca == 0 && reserva == 0) {
			return;
		}

		Produto travado = produtoRepository.buscarPorIdsComLock(List.of(produto.getId()), empresaId).stream().findFirst().orElse(produto);
		double fisico = travado.getEstoque() == null ? 0d : travado.getEstoque();
		double reservado = travado.getEstoqueReservado() == null ? 0d : travado.getEstoqueReservado();
		double novoFisico = fisico + diferenca;
		double novoReservado = reservado + reserva;

		if (novoReservado < 0) {
			throw new MsgApiException("Reserva insuficiente para liberar o produto " + travado.getNome() + " (reservado: " + reservado + ", solicitado: " + quantidade + ").");
		}
		if (novoFisico < novoReservado) {
			if (reserva > 0) {
				throw new MsgApiException("Estoque disponível insuficiente para reservar o produto " + travado.getNome()
						+ " (disponível: " + (fisico - reservado) + ", solicitado: " + quantidade + ").");
			}
			throw new MsgApiException("Estoque insuficiente para o produto " + travado.getNome() + " (disponível: " + (fisico - reservado) + ").");
		}

		travado.setEstoque(novoFisico);
		travado.setEstoqueReservado(novoReservado);
		produtoRepository.saveAndFlush(travado);
	}

	// ====================Conversão para DTO====================

	private MovimentacaoProdutoDTO converterParaDto(MovimentacaoProduto movimentacaoProduto) {
		MovimentacaoProdutoDTO dto = new MovimentacaoProdutoDTO();
		dto.setId(movimentacaoProduto.getId());
		dto.setQuantidade(movimentacaoProduto.getQuantidade());
		dto.setDataMovimento(movimentacaoProduto.getDataMovimento());
		dto.setValor(movimentacaoProduto.getValor());
		dto.setTipoMovimentacaoProduto(movimentacaoProduto.getTipoMovimentacaoProduto());
		dto.setProdutoId(movimentacaoProduto.getProduto().getId());
		dto.setProdutoNome(movimentacaoProduto.getProduto().getNome());
		if (movimentacaoProduto.getMovimentacaoCancelada() != null) {
			dto.setMovimentacaoCanceladaId(movimentacaoProduto.getMovimentacaoCancelada().getId());
		}
		/*Pedido é opcional (perda, extravio, descarte)*/
		if (movimentacaoProduto.getPedido() != null) {
			dto.setPedidoId(movimentacaoProduto.getPedido().getId());
			dto.setNumeroPedido(movimentacaoProduto.getPedido().getNumeroPedido());
		}
		dto.setEmpresaId(movimentacaoProduto.getEmpresa().getId());
		return dto;
	}

	private List<MovimentacaoProdutoDTO> converterListaParaDto(List<MovimentacaoProduto> movimentacoes) {
		return movimentacoes.stream().map(this::converterParaDto).toList();
	}

	// ====================dentro dos métodos do
	// service===============================

	// Verificar se está em uso
	// Realizar um consulta com integração para saber se pode deletar
	// Fazer copia e backup
	// Fazer inumeras validações de regra de negocio
	// Fazer validações
	// Lançar exeções
	// Escrever regras de negócio

}
