package br.com.jdeverp.pro.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.jdeverp.pro.app.JDevERPPROApplication;
import br.com.jdeverp.pro.model.Categoria;

/**
 * Controle otimista (@Version) contra o PostgreSQL real. Sem transação de teste:
 * cada chamada do repository é uma transação, e o objeto lido fica desligado (detached).
 */
@SpringBootTest(classes = JDevERPPROApplication.class)
@TestPropertySource(locations = "classpath:application.properties")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class TestVersaoOtimistaBanco {

	private static final Long EMPRESA_ID = 1L;
	private static final String MARCA = "ver" + Long.toString(System.nanoTime(), 36);

	@Autowired private CategoriaRepository categoriaRepository;
	@Autowired private EmpresaRepository empresaRepository;
	@Autowired private JdbcTemplate jdbcTemplate;
	@Autowired private PlatformTransactionManager transactionManager;

	@AfterAll
	void apagarDadosDoTeste() {
		new TransactionTemplate(transactionManager).executeWithoutResult(status ->
				jdbcTemplate.update("delete from categoria where nome like ?", "%" + MARCA + "%"));
	}

	@Test
	public void testVersaoComecaEmZeroEIncrementaACadaGravacao() {
		Categoria nova = new Categoria();
		nova.setNome("Categoria versao " + MARCA + " 1");
		nova.setEmpresa(empresaRepository.findById(EMPRESA_ID).orElseThrow());
		Long id = categoriaRepository.saveAndFlush(nova).getId();
		assertEquals(0L, versaoNoBanco(id));

		Categoria lida = categoriaRepository.buscarPorId(id, EMPRESA_ID).orElseThrow();
		lida.setNome("Categoria versao " + MARCA + " 1 editada");
		categoriaRepository.saveAndFlush(lida);
		assertEquals(1L, versaoNoBanco(id));
	}

	/** Dois leitores pegam a mesma versão; o primeiro grava; o segundo, com a versão velha, é recusado. */
	@Test
	public void testAtualizacaoComVersaoVelhaEhRecusadaEDadoFicaComOPrimeiro() {
		Categoria nova = new Categoria();
		nova.setNome("Categoria versao " + MARCA + " 2");
		nova.setEmpresa(empresaRepository.findById(EMPRESA_ID).orElseThrow());
		Long id = categoriaRepository.saveAndFlush(nova).getId();

		Categoria primeiro = categoriaRepository.buscarPorId(id, EMPRESA_ID).orElseThrow();
		Categoria segundo = categoriaRepository.buscarPorId(id, EMPRESA_ID).orElseThrow();

		primeiro.setNome("Categoria versao " + MARCA + " 2 primeiro");
		categoriaRepository.saveAndFlush(primeiro);

		segundo.setNome("Categoria versao " + MARCA + " 2 segundo");
		assertThrows(ObjectOptimisticLockingFailureException.class, () -> categoriaRepository.saveAndFlush(segundo));

		assertEquals(1L, versaoNoBanco(id));
		String nomeNoBanco = jdbcTemplate.queryForObject("select nome from categoria where id = ?", String.class, id);
		assertEquals("Categoria versao " + MARCA + " 2 primeiro", nomeNoBanco);
	}

	private long versaoNoBanco(Long id) {
		Long versao = jdbcTemplate.queryForObject("select version from categoria where id = ?", Long.class, id);
		return versao;
	}
}
