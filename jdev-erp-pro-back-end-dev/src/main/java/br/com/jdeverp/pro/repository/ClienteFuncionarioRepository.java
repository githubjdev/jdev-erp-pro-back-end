package br.com.jdeverp.pro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.jdeverp.pro.model.ClienteFuncionario;
import jakarta.transaction.Transactional;

@Repository
public interface ClienteFuncionarioRepository extends JpaJdevRepository<ClienteFuncionario, Long> {

    /*
     * Busca todas as relações cliente/funcionario da empresa passada como parametro
     */
    @Query("select c from ClienteFuncionario c where c.empresa.id = :idEmpresa")
    List<ClienteFuncionario> findAll(@Param("idEmpresa") Long idEmpresa);
    
    
    @Query("select c from ClienteFuncionario c where c.pessoa.id = :idPessoa and c.empresa.id = :idEmpresa")
    ClienteFuncionario findByPessoa(@Param("idPessoa") Long idPessoa, @Param("idEmpresa") Long idEmpresa);

    /*Clientes/funcionários ativos (pessoa ativa) da empresa: é o que conta para o limite do plano (P33, decisão 2026-12-10)*/
    @Query("select count(c.id) from ClienteFuncionario c where c.empresa.id = :idEmpresa and c.pessoa.ativo = true")
    long totalAtivos(@Param("idEmpresa") Long idEmpresa);


    /*Busca por partes ou nome completo da pessoa relacionada e da empresa passada por parametro*/
    @Query("select c from ClienteFuncionario c where c.empresa.id = :idEmpresa "
                                + " and unaccent(upper(trim(c.pessoa.nome))) "
                                + " like unaccent(upper(concat('%', trim(:nome) ,'%')))" )
    List<ClienteFuncionario> buscaPorNome(@Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);


    /*Busca por partes do e-mail da pessoa relacionada, sem diferenciar maiúsculas, da empresa passada por parametro*/
    @Query("select c from ClienteFuncionario c where c.empresa.id = :idEmpresa "
                                + " and upper(trim(c.pessoa.email)) "
                                + " like upper(concat('%', trim(:email) ,'%')) "
                                + " order by c.pessoa.nome" )
    List<ClienteFuncionario> buscaPorEmail(@Param("email") String email, @Param("idEmpresa") Long idEmpresa);


    /*Busca pelo telefone da pessoa relacionada comparando só os dígitos (sem espaço, hífen ou parênteses), da empresa passada por parametro*/
    @Query("select c from ClienteFuncionario c where c.empresa.id = :idEmpresa "
                                + " and replace(replace(replace(replace(trim(c.pessoa.telefone), ' ', ''), '-', ''), '(', ''), ')', '') "
                                + " like concat('%', :digitos ,'%') "
                                + " order by c.pessoa.nome" )
    List<ClienteFuncionario> buscaPorTelefone(@Param("digitos") String digitos, @Param("idEmpresa") Long idEmpresa);
    
    
    /*Retorna true se já existir relacionamento com a mesma pessoa para a mesma empresa, no caso não podemos deixar salvar para não ficar repetido no banco de dados*/
    @Query("select count(c.id) > 0 from ClienteFuncionario c where c.empresa.id = :idEmpresa "
            + " and unaccent(upper(trim(c.pessoa.nome))) "
            + " = unaccent(upper(trim(:nome)))")
    boolean existePorNome(@Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);
    
    @Query("select count(c.id) > 0 from ClienteFuncionario c where c.empresa.id = :idEmpresa "
            + " and c.pessoa.id = :idPessoa and c.empresa.id = :idEmpresa")
    boolean existeParaPessoa(@Param("idPessoa") Long idPessoa, @Param("idEmpresa") Long idEmpresa);
    
    /*Verifica se existe outro registro no banco de dados com a mesma pessoa (nome) mas ID diferentes da que está tentando atualizar*/
    @Query("select count(c.id) > 0 from ClienteFuncionario c where c.empresa.id = :idEmpresa "
            + " and unaccent(upper(trim(c.pessoa.nome))) "
            + " = unaccent(upper(trim(:nome))) and c.id <> :id")
    boolean existePorNomeDiferenteId(@Param("id") Long id, @Param("nome") String nome, @Param("idEmpresa") Long idEmpresa);    
    
    /*Delete de um relacionamento cliente/funcionario de uma determinada empresa*/
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ClienteFuncionario c where c.empresa.id = :idEmpresa and c.id = :id")
    void deleteById(@Param("id") Long id, @Param("idEmpresa") Long idEmpresa);
    
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update cliente_funcionario set usuario_id = null where empresa_id = :idEmpresa and usuario_id = :id", nativeQuery = true)
    void removeUserClienteFuncionarioId(@Param("id") Long id, @Param("idEmpresa") Long idEmpresa);

}
