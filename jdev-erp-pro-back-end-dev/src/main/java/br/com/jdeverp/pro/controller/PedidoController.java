package br.com.jdeverp.pro.controller;

import br.com.jdeverp.pro.dto.RespostaApi;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.jdeverp.pro.dto.HistoricoComprasDTO;
import br.com.jdeverp.pro.dto.MotivoStatusDTO;
import br.com.jdeverp.pro.dto.PedidoComItensDTO;
import br.com.jdeverp.pro.dto.PedidoDTO;
import br.com.jdeverp.pro.dto.RecebimentoCompraDTO;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.model.Pedido;
import br.com.jdeverp.pro.service.PedidoService;
import br.com.jdeverp.pro.service.UsuarioLogadoService;
import jakarta.validation.Valid;

@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/pedido")
public class PedidoController {

        @Autowired
        private PedidoService pedidoService;

        @Autowired
        private UsuarioLogadoService usuarioLogadoService;

        @PostMapping("/salvar")
        public ResponseEntity<PedidoDTO> salvar(@RequestBody @Valid Pedido pedido) {
                return ResponseEntity.ok(pedidoService.salvar(pedido));
        }

        /*Cria o pedido já com a lista de itens; preço e totais são calculados no servidor*/
        @PostMapping("/salvarComItens")
        public ResponseEntity<PedidoDTO> salvarComItens(@RequestBody @Valid PedidoComItensDTO pedido) {
                return ResponseEntity.ok(pedidoService.salvarComItens(pedido));
        }

        /*Atualiza dados e itens de um pedido aguardando pagamento ou com pagamento recusado*/
        @PostMapping("/atualizarComItens")
        public ResponseEntity<PedidoDTO> atualizarComItens(@RequestBody @Valid PedidoComItensDTO pedido) {
                return ResponseEntity.ok(pedidoService.atualizarComItens(pedido));
        }

        /*Muda o status (máquina de status). Só ADMIN, VENDEDOR ou GERENTE. Aprovar pagamento baixa o estoque.*/
        @PreAuthorize("hasAnyAuthority('ROLE_ADMIN','ROLE_VENDEDOR','ROLE_GERENTE')")
        @PatchMapping("/alterarStatus/{id}/{statusPedido}")
        public ResponseEntity<PedidoDTO> alterarStatus(@PathVariable Long id, @PathVariable StatusPedido statusPedido,
                        @RequestBody(required = false) MotivoStatusDTO corpo) {
                return ResponseEntity.ok(pedidoService.alterarStatus(id, statusPedido, corpo == null ? null : corpo.getMotivo()));
        }

        /*Recebe parte ou o total de uma compra paga. Sem nada pendente, o pedido vai para RECEBIDO.*/
        @PreAuthorize("hasAnyAuthority('ROLE_ADMIN','ROLE_VENDEDOR','ROLE_GERENTE')")
        @PostMapping("/receberItens/{id}")
        public ResponseEntity<PedidoDTO> receberItens(@PathVariable Long id, @RequestBody @Valid RecebimentoCompraDTO recebimento) {
                return ResponseEntity.ok(pedidoService.receberItens(id, recebimento));
        }

        @PostMapping("/atualizar")
        public ResponseEntity<PedidoDTO> atualizar(@RequestBody @Valid Pedido pedido) {
                return ResponseEntity.ok(pedidoService.atualizar(pedido));
        }

        /*Filtro por período (yyyy-MM-dd, opcional) e status (opcional)*/
        @GetMapping("/filtrar")
        public ResponseEntity<List<PedidoDTO>> filtrar(
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
                        @RequestParam(required = false) StatusPedido status) {
                return ResponseEntity.ok(pedidoService.filtrar(dataInicio, dataFim, status,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        /*Histórico de compras do cliente/funcionário: só vendas realizadas*/
        @GetMapping("/historicoCliente/{idCliente}")
        public ResponseEntity<HistoricoComprasDTO> historicoDoCliente(@PathVariable Long idCliente) {
                return ResponseEntity.ok(pedidoService.historicoDoCliente(idCliente,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/listar")
        public ResponseEntity<List<PedidoDTO>> findAll() {
                return ResponseEntity.ok(pedidoService.findAll(
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/buscaPorNumeroPedido/{numeroPedido}")
        public ResponseEntity<List<PedidoDTO>> buscaPorNumeroPedido(@PathVariable String numeroPedido) {
                return ResponseEntity.ok(pedidoService.buscaPorNumeroPedido(numeroPedido,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/existePorNumeroPedido/{numeroPedido}")
        public ResponseEntity<Boolean> existePorNumeroPedido(@PathVariable String numeroPedido) {
                return ResponseEntity.ok(pedidoService.existePorNumeroPedido(numeroPedido,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/existePorNumeroPedidoDiferenteId/{id}/{numeroPedido}")
        public ResponseEntity<Boolean> existePorNumeroPedidoDiferenteId(
                        @PathVariable Long id, @PathVariable String numeroPedido) {
                return ResponseEntity.ok(pedidoService.existePorNumeroPedidoDiferenteId(id, numeroPedido,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/listarTodos")
        public ResponseEntity<List<PedidoDTO>> listar() {
                return ResponseEntity.ok(pedidoService.listar(
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/buscarPorId/{id}")
        public ResponseEntity<PedidoDTO> buscarPorId(@PathVariable Long id) {
                return pedidoService.buscarPorId(id, usuarioLogadoService.getEmpresaIdLogada())
                                .map(ResponseEntity::ok)
                                .orElseGet(() -> ResponseEntity.notFound().build());
        }

        @GetMapping("/existePorId/{id}")
        public ResponseEntity<Boolean> existsById(@PathVariable Long id) {
                return ResponseEntity.ok(pedidoService.existsById(id,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @PostMapping("/buscarPorIds")
        public ResponseEntity<List<PedidoDTO>> buscarPorIds(@RequestBody Iterable<Long> ids) {
                return ResponseEntity.ok(pedidoService.buscarPorIds(ids,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/total")
        public ResponseEntity<Long> total() {
                return ResponseEntity.ok(pedidoService.total(
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/paginado")
        public ResponseEntity<Page<PedidoDTO>> listarPaginado(
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "10") int size,
                        @RequestParam(defaultValue = "id") String sort,
                        @RequestParam(defaultValue = "asc") String direction) {
                Sort.Direction sortDirection = direction.equalsIgnoreCase("asc")
                                ? Sort.Direction.ASC : Sort.Direction.DESC;
                Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sort));
                return ResponseEntity.ok(pedidoService.listarPaginado(
                                usuarioLogadoService.getEmpresaIdLogada(), pageable));
        }

        @DeleteMapping("/deletar/{id}")
        public ResponseEntity<RespostaApi<Void>> deleteById(@PathVariable Long id) {
                pedidoService.deleteById(id, usuarioLogadoService.getEmpresaIdLogada());
                return ResponseEntity.ok(RespostaApi.mensagem("Pedido deletado com sucesso."));
        }

        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        @DeleteMapping("/deletarTodos")
        public ResponseEntity<Long> deleteAll() {
                return ResponseEntity.ok(pedidoService.deleteAll(
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @PreAuthorize("hasAuthority('ROLE_ADMIN')")
        @DeleteMapping("/deletarTodosPorIds")
        public ResponseEntity<Void> deletarAllById(@RequestBody Iterable<Long> ids) {
                pedidoService.deletarAllById(ids,
                                usuarioLogadoService.getEmpresaIdLogada());
                return ResponseEntity.noContent().build();
        }
}
