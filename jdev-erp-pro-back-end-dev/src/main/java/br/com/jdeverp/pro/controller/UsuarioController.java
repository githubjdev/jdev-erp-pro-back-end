package br.com.jdeverp.pro.controller;

import br.com.jdeverp.pro.dto.RespostaApi;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.jdeverp.pro.dto.AlterarSenhaDTO;
import br.com.jdeverp.pro.dto.LoginDTO;
import br.com.jdeverp.pro.dto.RefreshTokenDTO;
import br.com.jdeverp.pro.dto.TokenDTO;
import br.com.jdeverp.pro.dto.UsuarioDto;
import br.com.jdeverp.pro.service.UsuarioLogadoService;
import br.com.jdeverp.pro.service.UsuarioService;
import jakarta.validation.Valid;

/*Cada controller tem um contexto, recebe dados do front-end, api, integração e etc*/
/*Consultas: qualquer usuário logado (dados da empresa dele). Cadastro, edição e exclusão de usuários: só ROLE_ADMIN*/
@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/usuario")
public class UsuarioController {
	
	@Autowired
	private UsuarioService usuarioService;
	
	@Autowired
	private UsuarioLogadoService usuarioLogadoService;
	
	
	@PreAuthorize("hasAuthority('ROLE_ADMIN')")
	@PostMapping("/salvar")
	public ResponseEntity<UsuarioDto> salvar(@RequestBody @Valid UsuarioDto usuarioDto){
		
		UsuarioDto usuarioSalvo = usuarioService.salvar(usuarioDto);
		
		return ResponseEntity.ok(usuarioSalvo);
	}
	
	@PreAuthorize("hasAuthority('ROLE_ADMIN')")
	@PostMapping("/atualizar")
	public ResponseEntity<UsuarioDto> atualizar(@RequestBody @Valid UsuarioDto usuarioDto){
		
		UsuarioDto usuarioSalvo = usuarioService.atualizar(usuarioDto);
		
		return ResponseEntity.ok(usuarioSalvo);
	}
	
	
	/*Ponto de acesso (end-point): /api/usuario/login */
	/*Única rota pública (SecurityConfig): sobrepõe o isAuthenticated() da classe*/
	@PreAuthorize("permitAll()")
	@PostMapping("/login")
	public ResponseEntity<TokenDTO> login(@RequestBody  @Valid LoginDTO login){
		
		TokenDTO tokebDto = usuarioService.login(login);

		return ResponseEntity.ok(tokebDto);
	}

	/*Renova o par de tokens com o refresh token. Público: o token de acesso pode já ter vencido.*/
	/*Recusa com 401 se o refresh token não vale, foi trocado por outro, ou a sessão foi substituída.*/
	@PreAuthorize("permitAll()")
	@PostMapping("/refresh")
	public ResponseEntity<TokenDTO> refresh(@RequestBody @Valid RefreshTokenDTO dto) {
		return ResponseEntity.ok(usuarioService.renovarToken(dto.getRefreshToken()));
	}
	
	
	/*Encerra a sessão de quem chama: o token deixa de valer na hora, sem esperar a expiração*/
	@PostMapping("/logout")
	public ResponseEntity<RespostaApi<Void>> logout(){

		usuarioService.logout();

		return ResponseEntity.ok(RespostaApi.mensagem("Sessão encerrada com sucesso!"));
	}


	@PostMapping("/alterarSenha")
	public ResponseEntity<RespostaApi<Void>> alterarSenha(@RequestBody  @Valid AlterarSenhaDTO dto){
		
		usuarioService.alterarSenha(dto);
		
		return ResponseEntity.ok(RespostaApi.mensagem("Senha alterada com sucesso!"));
	}
	
	
	@GetMapping("/listar")
	public ResponseEntity<List<UsuarioDto>> listarUsuarios(){
		
		return ResponseEntity.ok(usuarioService.listar(usuarioLogadoService.getEmpresaIdLogada()));
	}
	
	
	@GetMapping("/buscarPorId/{id}")
	public ResponseEntity<UsuarioDto> buscarPorId(@PathVariable(required = true, value = "id") Long idUser){
		return ResponseEntity.ok(usuarioService.buscarPorIdDto(idUser, usuarioLogadoService.getEmpresaIdLogada()));
	}
	
	
	@PreAuthorize("hasAuthority('ROLE_ADMIN')")
	@DeleteMapping("/deletar/{id}")
	public ResponseEntity<RespostaApi<Void>> deletePorId(@PathVariable(required = true, value = "id") Long idUser){
		
		usuarioService.deleteById(idUser, usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(RespostaApi.mensagem("Usuário deletado com sucesso!"));
	}
	
	
	@GetMapping("/paginado")
	public ResponseEntity<List<UsuarioDto>> listarPaginado(@RequestParam(defaultValue = "0") int page,
														 @RequestParam(defaultValue = "10") int size,
														 @RequestParam(defaultValue = "id") String sort,
														 @RequestParam(defaultValue = "asc") String direction){
		
		Sort.Direction sortDirection = direction.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
	    Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sort));
	    
	    List<UsuarioDto> retorno = usuarioService.listarPaginadoDto(usuarioLogadoService.getEmpresaIdLogada(), pageable);
	    
	    return ResponseEntity.ok(retorno);
	}
	
	
	@GetMapping("/buscar-por-nome")
	public ResponseEntity<List<UsuarioDto>> buscarPorNome(@RequestParam(required = true) String nome){
		
		List<UsuarioDto> dtos = usuarioService.buscaPorNomeDto(nome, usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(dtos);
	}
	
	
	@GetMapping("/buscar-por-login/{login}")
	public ResponseEntity<UsuarioDto> buscarPorLogin(@PathVariable(required = true, value = "login") String login){
		
		UsuarioDto dto = usuarioService.buscaPorLoginDto(login, usuarioLogadoService.getEmpresaIdLogada());
		
		if (dto == null) {
			return ResponseEntity.notFound().build();
		}
		
		return ResponseEntity.ok(dto);
	}
	
	
	@GetMapping("/total")
	public ResponseEntity<Long> obterTotal(){
		
		long total = usuarioService.total(usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(total);
	}
	
	
	@GetMapping("/existe/{id}")
	public ResponseEntity<Boolean> verificarExistencia(@PathVariable(required = true, value = "id") Long idUser){
		
		boolean existe = usuarioService.existsById(idUser, usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(existe);
	}
	

	@GetMapping("/existe-por-nome")
	public ResponseEntity<Boolean> existePorNome(@RequestParam(required = true) String nome){

		return ResponseEntity.ok(usuarioService.existePorNome(nome, usuarioLogadoService.getEmpresaIdLogada()));
	}


	@GetMapping("/existe-por-nome-diferente-id/{id}")
	public ResponseEntity<Boolean> existePorNomeDiferenteId(@PathVariable(required = true, value = "id") Long idUser,
															@RequestParam(required = true) String nome){

		return ResponseEntity.ok(usuarioService.existePorNomeDiferenteId(idUser, nome, usuarioLogadoService.getEmpresaIdLogada()));
	}

	
	@PostMapping("/buscar-por-ids")
	public ResponseEntity<List<UsuarioDto>> buscarPorIds(@RequestBody List<Long> ids){
		
		List<UsuarioDto> dtos = usuarioService.buscarPorIdsDto(ids, usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(dtos);
	}
	
	
	@PreAuthorize("hasAuthority('ROLE_ADMIN')")
	@DeleteMapping("/deletar-todos")
	public ResponseEntity<RespostaApi<Void>> deletarTodosUsuarios(){
		
		long deletados = usuarioService.deleteAll(usuarioLogadoService.getEmpresaIdLogada());
		
		return ResponseEntity.ok(RespostaApi.mensagem("Total de " + deletados + " usuários deletados com sucesso! Os administradores foram mantidos."));
	}
	
}
