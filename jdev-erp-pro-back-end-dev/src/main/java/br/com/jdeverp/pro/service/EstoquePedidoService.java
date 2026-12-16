package br.com.jdeverp.pro.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.jdeverp.pro.enums.TipoMovimentacaoProduto;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.enums.TipoPedido;
import br.com.jdeverp.pro.exception.MsgApiException;
import br.com.jdeverp.pro.model.ItemPedido;
import br.com.jdeverp.pro.model.MovimentacaoProduto;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.model.Produto;
import br.com.jdeverp.pro.repository.ItemPedidoRepository;
import br.com.jdeverp.pro.repository.MovimentacaoProdutoRepository;
import br.com.jdeverp.pro.repository.ProdutoRepository;

/**
 * Movimento de estoque dos itens de um pedido: VENDA e BRINDE saem na baixa (faturamento); COMPRA entra item a item no recebimento, podendo ser em partes.
 * Cancelar ou devolver desfaz o que já foi movimentado.
 * Os produtos são lidos com lock pessimista (ordenados por id) para duas operações simultâneas não passarem do estoque.
 * Cada movimento gera uma MovimentacaoProduto ligada ao pedido.
 */
@Service
public class EstoquePedidoService {

	/*Tolerância para comparar quantidades decimais*/
	private static final double EPSILON = 1e-9;

	@Autowired
	private ProdutoRepository produtoRepository;

	@Autowired
	private ItemPedidoRepository itemPedidoRepository;

	@Autowired
	private MovimentacaoProdutoRepository movimentacaoProdutoRepository;

	/*Diferença de estoque a aplicar: entrada soma, saída subtrai, reserva/liberação não mexem*/
	public static double delta(TipoMovimentacaoProduto tipo, Double quantidade) {
		if (tipo == null || quantidade == null) {
			return 0;
		}
		if (tipo.isEntrada()) {
			return quantidade;
		}
		if (tipo.isSaida()) {
			return -quantidade;
		}
		return 0;
	}

	/*Tipo de movimento que o pedido gera ao ter o pagamento aprovado; null = o tipo de pedido não mexe no estoque*/
	public static TipoMovimentacaoProduto movimentoDoPedido(TipoPedido tipoPedido) {
		if (tipoPedido == null) {
			return null;
		}
		return switch (tipoPedido) {
			case VENDA -> TipoMovimentacaoProduto.SAIDA_VENDA;
			case BRINDE -> TipoMovimentacaoProduto.SAIDA_BRINDE;
			case BONIFICACAO -> TipoMovimentacaoProduto.SAIDA_BONIFICACAO;
			case COMPRA -> TipoMovimentacaoProduto.ENTRADA_COMPRA;
			default -> null;
		};
	}

	/*Status em que a saída de venda e brinde acontece: no faturamento, quando a mercadoria sai. A compra não tem baixa de um status só: entra no recebimento, em partes (regra 111).*/
	public static StatusPedido momentoDaBaixa(TipoPedido tipoPedido) {
		return tipoPedido == TipoPedido.COMPRA ? StatusPedido.RECEBIDO : StatusPedido.FATURADO;
	}

	public static boolean movimentaEstoque(TipoPedido tipoPedido) {
		return movimentoDoPedido(tipoPedido) != null;
	}

	/*Movimento que desfaz o do pedido (cancelamento ou devolução)*/
	static TipoMovimentacaoProduto movimentoDeEstorno(TipoMovimentacaoProduto original) {
		return switch (original) {
			case SAIDA_VENDA -> TipoMovimentacaoProduto.ENTRADA_DEVOLUCAO_CLIENTE;
			case SAIDA_BRINDE, SAIDA_BONIFICACAO -> TipoMovimentacaoProduto.ENTRADA_AJUSTE;
			case ENTRADA_COMPRA -> TipoMovimentacaoProduto.SAIDA_DEVOLUCAO_FORNECEDOR;
			default -> throw new MsgApiException("Tipo de movimento sem estorno definido: " + original);
		};
	}

	/*Quanto já entrou no estoque de um item de compra*/
	public static double quantidadeRecebida(ItemPedido item) {
		return item.getQuantidadeRecebida() == null ? 0d : item.getQuantidadeRecebida();
	}

	/*Quanto ainda falta receber de um item de compra*/
	public static double quantidadePendente(ItemPedido item) {
		return Math.max(0d, item.getQuantidade() - quantidadeRecebida(item));
	}

	/*Baixa de venda e brinde (saída, no faturamento). Compra não passa aqui: a entrada é feita em receber().*/
	@Transactional
	public void baixar(Pedido pedido) {
		TipoMovimentacaoProduto tipo = movimentoDoPedido(pedido.getTipoPedido());
		if (tipo == null || !tipo.isSaida()) {
			return;
		}
		List<ItemPedido> itens = itensDoPedido(pedido);
		aplicar(pedido, itens, tipo, ItemPedido::getQuantidade);
		pedido.setEstoqueBaixado(true);
	}

	/*Desfaz o movimento do pedido (só chamado se o estoque já foi movimentado). Compra devolve só o que foi recebido.*/
	@Transactional
	public void estornar(Pedido pedido) {
		TipoMovimentacaoProduto original = movimentoDoPedido(pedido.getTipoPedido());
		if (original == null) {
			return;
		}
		Function<ItemPedido, Double> quantidadeDoItem = original.isEntrada()
				? EstoquePedidoService::quantidadeRecebida
				: ItemPedido::getQuantidade;
		aplicar(pedido, itensDoPedido(pedido), movimentoDeEstorno(original), quantidadeDoItem);
		pedido.setEstoqueBaixado(false);
	}

	/*Entrada de compra em partes. Recebe, por id de item, a quantidade que chegou agora; nunca mais que o pendente.
	 * Devolve true quando o pedido ficou totalmente recebido.*/
	@Transactional
	public boolean receber(Pedido pedido, Map<Long, Double> quantidadePorItem) {
		List<ItemPedido> itens = itensDoPedido(pedido);
		if (itens.isEmpty()) {
			throw new MsgApiException("O pedido não possui itens para receber.");
		}

		Map<Long, ItemPedido> porId = itens.stream().collect(Collectors.toMap(ItemPedido::getId, i -> i));
		for (Map.Entry<Long, Double> entrada : quantidadePorItem.entrySet()) {
			ItemPedido item = porId.get(entrada.getKey());
			if (item == null) {
				throw new MsgApiException("O item " + entrada.getKey() + " não pertence a este pedido.");
			}
			double quantidade = entrada.getValue() == null ? 0d : entrada.getValue();
			if (quantidade <= 0) {
				throw new MsgApiException("Quantidade recebida do produto " + item.getProduto().getNome() + " deve ser maior que zero.");
			}
			if (quantidade > quantidadePendente(item) + EPSILON) {
				throw new MsgApiException("Quantidade recebida do produto " + item.getProduto().getNome() + " (" + quantidade
						+ ") é maior que a pendente (" + quantidadePendente(item) + ").");
			}
		}

		for (ItemPedido item : itens) {
			Double quantidade = quantidadePorItem.get(item.getId());
			if (quantidade != null && quantidade > 0) {
				item.setQuantidadeRecebida(quantidadeRecebida(item) + quantidade);
			}
		}
		itemPedidoRepository.saveAll(itens);

		aplicar(pedido, itens, TipoMovimentacaoProduto.ENTRADA_COMPRA,
				item -> quantidadePorItem.getOrDefault(item.getId(), 0d));
		pedido.setEstoqueBaixado(true);

		return itens.stream().allMatch(i -> quantidadePendente(i) <= EPSILON);
	}

	/*Recebe tudo o que falta de uma compra (usado quando o pedido vai direto para RECEBIDO)*/
	@Transactional
	public void receberPendentes(Pedido pedido) {
		Map<Long, Double> pendentes = itensDoPedido(pedido).stream()
				.filter(i -> quantidadePendente(i) > EPSILON)
				.collect(Collectors.toMap(ItemPedido::getId, EstoquePedidoService::quantidadePendente));
		receber(pedido, pendentes);
	}

	/*Compra com algo já recebido: não pode ser cancelada, só recebida até o fim ou devolvida depois*/
	public boolean possuiRecebimento(Pedido pedido) {
		return itensDoPedido(pedido).stream().anyMatch(i -> quantidadeRecebida(i) > EPSILON);
	}

	/*Aplica o movimento: quantidadeDoItem diz quanto de cada item entra no movimento; zero não gera movimento*/
	private void aplicar(Pedido pedido, List<ItemPedido> itens, TipoMovimentacaoProduto tipo, Function<ItemPedido, Double> quantidadeDoItem) {
		if (itens.isEmpty()) {
			throw new MsgApiException("O pedido não possui itens para movimentar o estoque.");
		}

		List<ItemPedido> movimentados = itens.stream()
				.filter(i -> quantidadeDoItem.apply(i) > 0)
				.toList();
		if (movimentados.isEmpty()) {
			return;
		}

		Map<Long, Produto> produtos = produtosTravados(movimentados, pedido);

		if (tipo.isSaida()) {
			List<String> insuficientes = new ArrayList<>();
			for (ItemPedido item : movimentados) {
				Produto produto = produtos.get(item.getProduto().getId());
				double quantidade = quantidadeDoItem.apply(item);
				if (disponivelParaVenda(produto).compareTo(BigDecimal.valueOf(quantidade)) < 0) {
					insuficientes.add(produto.getNome() + " (disponível: " + disponivelParaVenda(produto).doubleValue() + ", solicitado: " + quantidade + ")");
				}
			}
			if (!insuficientes.isEmpty()) {
				throw new MsgApiException("Estoque insuficiente para os produtos: " + String.join("; ", insuficientes));
			}
		}

		movimentar(pedido, movimentados, produtos, tipo, quantidadeDoItem);
	}

	private void movimentar(Pedido pedido, List<ItemPedido> itens, Map<Long, Produto> produtos, TipoMovimentacaoProduto tipo,
			Function<ItemPedido, Double> quantidadeDoItem) {
		List<MovimentacaoProduto> movimentos = new ArrayList<>();
		for (ItemPedido item : itens) {
			Produto produto = produtos.get(item.getProduto().getId());
			double quantidade = quantidadeDoItem.apply(item);
			BigDecimal novo = disponivel(produto).add(BigDecimal.valueOf(delta(tipo, quantidade)));
			produto.setEstoque(novo.doubleValue());

			MovimentacaoProduto mov = new MovimentacaoProduto();
			mov.setProduto(produto);
			mov.setPedido(pedido);
			mov.setEmpresa(pedido.getEmpresa());
			mov.setQuantidade(quantidade);
			mov.setValor(valorProporcional(item, quantidade));
			mov.setTipoMovimentacaoProduto(tipo);
			mov.setDataMovimento(LocalDate.now());
			movimentos.add(mov);
		}
		produtoRepository.saveAll(produtos.values());
		movimentacaoProdutoRepository.saveAll(movimentos);
	}

	/*Valor do movimento proporcional à quantidade movimentada (recebimento em partes divide o total do item)*/
	private static BigDecimal valorProporcional(ItemPedido item, double quantidade) {
		if (item.getTotal() == null || item.getQuantidade() == null || item.getQuantidade() <= 0 || quantidade >= item.getQuantidade()) {
			return item.getTotal();
		}
		return item.getTotal().multiply(BigDecimal.valueOf(quantidade))
				.divide(BigDecimal.valueOf(item.getQuantidade()), 2, RoundingMode.HALF_UP);
	}

	private BigDecimal disponivel(Produto produto) {
		return BigDecimal.valueOf(produto.getEstoque() == null ? 0d : produto.getEstoque());
	}

	/*Disponível para saída: físico menos o reservado (reserva tira do disponível sem tirar do físico)*/
	private BigDecimal disponivelParaVenda(Produto produto) {
		double reservado = produto.getEstoqueReservado() == null ? 0d : produto.getEstoqueReservado();
		return disponivel(produto).subtract(BigDecimal.valueOf(reservado));
	}

	private List<ItemPedido> itensDoPedido(Pedido pedido) {
		return itemPedidoRepository.findAll(pedido.getId(), pedido.getEmpresa().getId());
	}

	private Map<Long, Produto> produtosTravados(List<ItemPedido> itens, Pedido pedido) {
		List<Long> ids = itens.stream().map(i -> i.getProduto().getId()).distinct().toList();
		if (ids.isEmpty()) {
			return Map.of();
		}
		return produtoRepository.buscarPorIdsComLock(ids, pedido.getEmpresa().getId()).stream()
				.collect(Collectors.toMap(Produto::getId, p -> p));
	}
}
