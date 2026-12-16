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

import br.com.jdeverp.pro.dto.PlanoDTO;
import br.com.jdeverp.pro.model.Plano;
import br.com.jdeverp.pro.service.PlanoService;
import jakarta.validation.Valid;

@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@RestController
@RequestMapping("/api/plano")
public class PlanoController {

        @Autowired
        private PlanoService planoService;

        @PostMapping("/salvar")
        public ResponseEntity<PlanoDTO> salvar(@RequestBody @Valid Plano plano) {
                return ResponseEntity.ok(planoService.salvar(plano));
        }

        @PostMapping("/atualizar")
        public ResponseEntity<PlanoDTO> atualizar(@RequestBody @Valid Plano plano) {
                return ResponseEntity.ok(planoService.atualizar(plano));
        }

        @GetMapping("/listar")
        public ResponseEntity<List<PlanoDTO>> findAll() {
                return ResponseEntity.ok(planoService.findAll());
        }

        @GetMapping("/buscarPorId/{id}")
        public ResponseEntity<PlanoDTO> buscarPorId(@PathVariable Long id) {
                return planoService.buscarPorId(id)
                                .map(ResponseEntity::ok)
                                .orElseGet(() -> ResponseEntity.notFound().build());
        }

        @GetMapping("/buscaPorNome/{nome}")
        public ResponseEntity<List<PlanoDTO>> buscaPorNome(@PathVariable String nome) {
                return ResponseEntity.ok(planoService.buscaPorNome(nome));
        }

        @GetMapping("/existePorNome/{nome}")
        public ResponseEntity<Boolean> existePorNome(@PathVariable String nome) {
                return ResponseEntity.ok(planoService.existePorNome(nome));
        }

        @GetMapping("/existePorNomeDiferenteId/{id}/{nome}")
        public ResponseEntity<Boolean> existePorNomeDiferenteId(
                        @PathVariable Long id, @PathVariable String nome) {
                return ResponseEntity.ok(planoService.existePorNomeDiferenteId(id, nome));
        }

        @DeleteMapping("/deletar/{id}")
        public ResponseEntity<RespostaApi<Void>> deleteById(@PathVariable Long id) {
                planoService.deleteById(id);
                return ResponseEntity.ok(RespostaApi.mensagem("Plano deletado com sucesso."));
        }
}
