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

import br.com.jdeverp.pro.dto.EmpresaDTO;
import br.com.jdeverp.pro.model.Empresa;
import br.com.jdeverp.pro.service.EmpresaService;
import jakarta.validation.Valid;

/*Empresa é dado global: só ROLE_ADMIN. Exceção: buscarPorId, em que o usuário comum vê só a própria empresa (regra no service)*/
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@RestController
@RequestMapping("/api/empresa")
public class EmpresaController {

        @Autowired
        private EmpresaService empresaService;

        @PostMapping("/salvar")
        public ResponseEntity<EmpresaDTO> salvar(@RequestBody @Valid Empresa empresa) {
                return ResponseEntity.ok(empresaService.salvar(empresa));
        }

        @PostMapping("/atualizar")
        public ResponseEntity<EmpresaDTO> atualizar(@RequestBody @Valid Empresa empresa) {
                return ResponseEntity.ok(empresaService.atualizar(empresa));
        }

        @PreAuthorize("isAuthenticated()")
        @GetMapping("/buscarPorId/{id}")
        public ResponseEntity<EmpresaDTO> buscarPorId(@PathVariable Long id) {
                return ResponseEntity.ok(empresaService.buscaPorId(id));
        }

        @GetMapping("/listar")
        public ResponseEntity<List<EmpresaDTO>> listar() {
                return ResponseEntity.ok(empresaService.findAll());
        }

        @GetMapping("/buscaPorNome/{nome}")
        public ResponseEntity<List<EmpresaDTO>> buscaPorNome(@PathVariable String nome) {
                return ResponseEntity.ok(empresaService.buscaPorNome(nome));
        }

        @GetMapping("/existePorNome/{nome}")
        public ResponseEntity<Boolean> existePorNome(@PathVariable String nome) {
                return ResponseEntity.ok(empresaService.existePorNome(nome));
        }

        @GetMapping("/existePorNomeDiferenteId/{id}/{nome}")
        public ResponseEntity<Boolean> existePorNomeDiferenteId(
                        @PathVariable Long id, @PathVariable String nome) {
                return ResponseEntity.ok(empresaService.existePorNomeDiferenteId(id, nome));
        }

        @DeleteMapping("/deletar/{id}")
        public ResponseEntity<RespostaApi<Void>> deleteById(@PathVariable Long id) {
                empresaService.deleteById(id);
                return ResponseEntity.ok(RespostaApi.mensagem("Empresa deletada com sucesso."));
        }
}