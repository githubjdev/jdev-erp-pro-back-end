package br.com.jdeverp.pro.repository;

import java.util.List;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.jdeverp.pro.anotacoes.IgnoreEmpresaId;
import br.com.jdeverp.pro.model.Usuario;
import jakarta.transaction.Transactional;

@Repository
public interface UsuarioRepository extends JpaJdevRepository<Usuario, Long> {

	@IgnoreEmpresaId(ignorar = true, motivo = "Usado pra login então a empresa é estabelecida depois do login do usuário")
	@Query("select u from Usuario u where u.login = :login")
	Usuario buscaPorLogin(@Param("login") String login);

	/*Usuários liberados da empresa: é o que conta para o limite do plano (P33, decisão 2026-12-10). Liberado nulo conta como bloqueado.*/
	@Query("select count(u.id) from Usuario u where u.empresa.id = :idEmpresa and u.liberado = true")
	long totalLiberados(@Param("idEmpresa") Long idEmpresa);

	/*
	 * Busca todos os usuários da empresa passada como parametro
	 */
	@Query("select u from Usuario u where u.empresa.id = :idEmpresa")
	List<Usuario> findAll(@Param("idEmpresa") Long idEmpresa);

	
	/*Busca os usuários por partes ou nome completo da pessoa vinculada e da empresa passada por parametro*/
	@Query("select u from Usuario u where u.empresa.id = :idEmpresa "
								+ " and unaccent(upper(trim(u.clienteFuncionario.pessoa.nome))) "
								+ " like unaccent(upper(concat('%', trim(:nome) ,'%')))")
	List<Usuario> buscaPorNome(@Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);
	
	
	/*Retorna true se já existir usuário com o mesmo nome da pessoa para a mesma empresa, no caso não podemos deixar salvar para não ficar repetido no banco de dados*/
	@Query("select count(u.id) > 0 from Usuario u where u.empresa.id = :idEmpresa "
			+ " and unaccent(upper(trim(u.login))) "
			+ " = unaccent(upper(trim(:login)))")
	boolean existePorLogin(@Param("login") String login, @Param("idEmpresa") Long idEmpresa);
	
	
	
	@Query("select count(u.id) > 0 from Usuario u where u.empresa.id = :idEmpresa "
			+ " and u.clienteFuncionario.pessoa.id = :idPessoa")
	boolean existePorPessoa(@Param("idPessoa") Long idPessoa, @Param("idEmpresa") Long idEmpresa);
	
	
	@Query("select count(u.id) > 0 from Usuario u where u.empresa.id = :idEmpresa "
			+ " and unaccent(upper(trim(u.clienteFuncionario.pessoa.nome))) "
			+ " = unaccent(upper(trim(:nome)))")
	boolean existePorNome(@Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);
	
	
	/*Verifica se existe outro usuário no banco de dados com o mesmo nome da pessoa mas ID diferentes da que está tentando atualizar*/
	@Query("select count(u.id) > 0 from Usuario u where u.empresa.id = :idEmpresa "
			+ " and unaccent(upper(trim(u.clienteFuncionario.pessoa.nome))) "
			+ " = unaccent(upper(trim(:nome))) and u.id <> :id")
    boolean existePorNomeDiferenteId(@Param("id") Long id, @Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);	
	
	/*Verifica se existe outro usuário no banco de dados com o mesmo nome da pessoa mas ID diferentes da que está tentando atualizar*/
	@Query("select count(u.id) > 0 from Usuario u where u.empresa.id = :idEmpresa "
			+ " and u.clienteFuncionario.pessoa.id = :pessoaId and u.id <> :usuarioId")
    boolean existeOutroUsuarioComPessoa(@Param("pessoaId") Long pessoaId, @Param("usuarioId") Long usuarioId, @Param("idEmpresa") Long idEmpresa);	
	
	
	/*Delete de um usuário de uma determinada empresa*/
	@Transactional
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from Usuario u where u.empresa.id = :idEmpresa and u.id = :id")
	void deleteById(@Param("id") Long id, @Param("idEmpresa") Long idEmpresa);
	
	@Transactional
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Usuario set tokenSessao = :token where id = :id and empresa.id = :idEmpresa")
	void updateTokenSessaoLogin(@Param("id") Long id, @Param("token") String token, @Param("idEmpresa") Long idEmpresa);

	/* Conta uma senha errada. No limite, o banco zera o contador e grava até quando a conta fica bloqueada: uma instrução só, atômica */
	@Transactional
	@Modifying(flushAutomatically = true)
	@Query("update Usuario set tentativasLoginFalhas = case when tentativasLoginFalhas + 1 >= :limite then 0 else tentativasLoginFalhas + 1 end, bloqueadoAteLogin = case when tentativasLoginFalhas + 1 >= :limite then :bloqueadoAte else bloqueadoAteLogin end where id = :id and empresa.id = :idEmpresa")
	void registrarFalhaLogin(@Param("id") Long id, @Param("limite") int limite,
			@Param("bloqueadoAte") LocalDateTime bloqueadoAte, @Param("idEmpresa") Long idEmpresa);

	/* Senha certa: zera o contador de erros e o bloqueio */
	@Transactional
	@Modifying(flushAutomatically = true)
	@Query("update Usuario set tentativasLoginFalhas = 0, bloqueadoAteLogin = null where id = :id and empresa.id = :idEmpresa")
	void zerarTentativasLogin(@Param("id") Long id, @Param("idEmpresa") Long idEmpresa);

	
/* Grava o par da sessão (acesso e refresh) de uma vez: login e renovação */
	@Transactional
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Usuario set tokenSessao = :token, refreshToken = :refresh where id = :id and empresa.id = :idEmpresa")
	void updateSessaoLogin(@Param("id") Long id, @Param("token") String token, @Param("refresh") String refresh,
			@Param("idEmpresa") Long idEmpresa);

	@Query(value ="""
			SELECT CASE
	           WHEN COUNT(*) > 0 THEN TRUE
	           ELSE FALSE
	       END
			FROM usuario u
			WHERE u.token_sessao = :token
			  AND u.empresa_id = :idEmpresa
			  AND u.id = :idUsuario;
		   """, nativeQuery = true)
	boolean existsByTokenParaUser(@Param("token") String token,
										 @Param("idUsuario") Long idUsuario, 
										 @Param("idEmpresa") Long idEmpresa);

}
