package br.com.jdeverp.pro.controller;

import br.com.jdeverp.pro.dto.RespostaApi;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.jdeverp.pro.dto.ChamadoDTO;
import br.com.jdeverp.pro.model.Chamado;
import br.com.jdeverp.pro.service.ChamadoService;
import br.com.jdeverp.pro.service.UsuarioLogadoService;
import jakarta.validation.Valid;

@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/chamado")
public class ChamadoController {

        @Autowired
        private ChamadoService chamadoService;

        @Autowired
        private UsuarioLogadoService usuarioLogadoService;

        @PostMapping("/salvar")
        public ResponseEntity<ChamadoDTO> salvar(@RequestBody @Valid Chamado chamado) {
                return ResponseEntity.ok(chamadoService.salvar(chamado));
        }

        @PostMapping("/atualizar")
        public ResponseEntity<ChamadoDTO> atualizar(@RequestBody @Valid Chamado chamado) {
                return ResponseEntity.ok(chamadoService.atualizar(chamado));
        }

        @GetMapping("/listar")
        public ResponseEntity<List<ChamadoDTO>> listar() {
                return ResponseEntity.ok(chamadoService.findAll(
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/buscarPorId/{id}")
        public ResponseEntity<ChamadoDTO> buscarPorId(@PathVariable Long id) {
                return chamadoService.buscarPorId(id, usuarioLogadoService.getEmpresaIdLogada())
                                .map(ResponseEntity::ok)
                                .orElseGet(() -> ResponseEntity.notFound().build());
        }

        @GetMapping("/buscaPorTitulo/{titulo}")
        public ResponseEntity<List<ChamadoDTO>> buscaPorTitulo(@PathVariable String titulo) {
                return ResponseEntity.ok(chamadoService.buscaPorTitulo(titulo,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/existePorTitulo/{titulo}")
        public ResponseEntity<Boolean> existePorTitulo(@PathVariable String titulo) {
                return ResponseEntity.ok(chamadoService.existePorTitulo(titulo,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/existePorTituloDiferenteId/{id}/{titulo}")
        public ResponseEntity<Boolean> existePorTituloDiferenteId(
                        @PathVariable Long id, @PathVariable String titulo) {
                return ResponseEntity.ok(chamadoService.existePorTituloDiferenteId(id, titulo,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @DeleteMapping("/deletar/{id}")
        public ResponseEntity<RespostaApi<Void>> deletePorId(@PathVariable Long id) {
                chamadoService.deleteById(id, usuarioLogadoService.getEmpresaIdLogada());
                return ResponseEntity.ok(RespostaApi.mensagem("Chamado deletado com sucesso."));
        }
}