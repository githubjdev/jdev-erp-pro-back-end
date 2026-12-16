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

import br.com.jdeverp.pro.dto.RoleUsuarioDTO;
import br.com.jdeverp.pro.model.RoleUsuario;
import br.com.jdeverp.pro.service.RoleUsuarioService;
import br.com.jdeverp.pro.service.UsuarioLogadoService;
import jakarta.validation.Valid;

@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@RestController
@RequestMapping("/api/roleUsuario")
public class RoleUsuarioController {

        @Autowired
        private RoleUsuarioService roleUsuarioService;

        @Autowired
        private UsuarioLogadoService usuarioLogadoService;

        @PostMapping("/salvar")
        public ResponseEntity<RoleUsuarioDTO> salvar(@RequestBody @Valid RoleUsuario roleUsuario) {
                return ResponseEntity.ok(roleUsuarioService.salvarDto(roleUsuario));
        }
        
        
        @PostMapping("/atualizar")
        public ResponseEntity<RoleUsuarioDTO> atualizar(@RequestBody @Valid RoleUsuario roleUsuario) {
                return ResponseEntity.ok(roleUsuarioService.atualizar(roleUsuario));
        }

        @GetMapping("/listar")
        public ResponseEntity<List<RoleUsuarioDTO>> listar() {
                return ResponseEntity.ok(roleUsuarioService.listar());
        }

        @GetMapping("/buscarPorId/{id}")
        public ResponseEntity<RoleUsuarioDTO> buscarPorId(@PathVariable Long id) {
                return roleUsuarioService.buscarPorId(id)
                                .map(ResponseEntity::ok)
                                .orElseGet(() -> ResponseEntity.notFound().build());
        }

        @GetMapping("/listarPorUsuario/{idUsuario}")
        public ResponseEntity<List<RoleUsuarioDTO>> findAllByUsuario(@PathVariable Long idUsuario) {
                return ResponseEntity.ok(roleUsuarioService.findAllByUsuario(idUsuario,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/listarPorRole/{idRole}")
        public ResponseEntity<List<RoleUsuarioDTO>> findAllByRoleAndEmpresa(@PathVariable Long idRole) {
                return ResponseEntity.ok(roleUsuarioService.findAllByRoleAndEmpresa(idRole,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @GetMapping("/existePorUsuarioERole/{idUsuario}/{idRole}")
        public ResponseEntity<Boolean> existePorUsuarioERole(
                        @PathVariable Long idUsuario, @PathVariable Long idRole) {
                return ResponseEntity.ok(roleUsuarioService.existePorUsuarioERole(idUsuario, idRole,
                                usuarioLogadoService.getEmpresaIdLogada()));
        }

        @DeleteMapping("/deletar/{id}")
        public ResponseEntity<RespostaApi<Void>> deleteById(@PathVariable Long id) {
                roleUsuarioService.deleteById(id);
                return ResponseEntity.ok(RespostaApi.mensagem("Role do usuário deletado com sucesso."));
        }

        @DeleteMapping("/deletarPorUsuarioERole/{idUsuario}/{idRole}")
        public ResponseEntity<RespostaApi<Void>> deleteByUsuarioAndRole(
                        @PathVariable Long idUsuario, @PathVariable Long idRole) {
                roleUsuarioService.deleteByUsuarioAndRole(idUsuario, idRole,
                                usuarioLogadoService.getEmpresaIdLogada());
                return ResponseEntity.ok(RespostaApi.mensagem("Role do usuário deletado com sucesso."));
        }
}
