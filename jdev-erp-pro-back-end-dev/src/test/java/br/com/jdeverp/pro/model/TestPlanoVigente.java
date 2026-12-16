package br.com.jdeverp.pro.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/* Regra do plano (P16, decidida em 2026-12-10): plano ativo e vigência de hoje em diante; vigência vazia é sem vencimento; ROLE_ADMIN não é bloqueado */
public class TestPlanoVigente {

	private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

	private static Empresa empresa(Boolean planoAtivo, LocalDate vigencia) {
		Empresa empresa = new Empresa();
		empresa.setPlanoAtivo(planoAtivo);
		empresa.setVigenciaPlano(vigencia);
		return empresa;
	}

	private static Usuario usuario(Empresa empresa, boolean admin) {
		Usuario usuario = new Usuario();
		usuario.setEmpresa(empresa);
		if (admin) {
			Role role = new Role();
			role.setAcesso("ROLE_ADMIN");
			usuario.getAcessos().add(role);
		}
		return usuario;
	}

	@Test
	public void testPlanoAtivoSemVencimentoEVigente() {
		assertTrue(empresa(true, null).planoVigente(HOJE));
	}

	@Test
	public void testPlanoVigenteNoDiaDoVencimento() {
		assertTrue(empresa(true, HOJE).planoVigente(HOJE));
	}

	@Test
	public void testPlanoVencidoOntemNaoEVigente() {
		assertFalse(empresa(true, HOJE.minusDays(1)).planoVigente(HOJE));
	}

	@Test
	public void testPlanoInativoNaoEVigente() {
		assertFalse(empresa(false, HOJE.plusYears(1)).planoVigente(HOJE));
	}

	@Test
	public void testPlanoAtivoNuloNaoEVigente() {
		assertFalse(empresa(null, null).planoVigente(HOJE));
	}

	@Test
	public void testUsuarioComumBloqueadoPorPlanoVencido() {
		assertTrue(usuario(empresa(true, HOJE.minusDays(1)), false).bloqueadoPorPlano(HOJE));
	}

	@Test
	public void testAdminNaoEBloqueadoPorPlanoVencido() {
		assertFalse(usuario(empresa(true, HOJE.minusDays(1)), true).bloqueadoPorPlano(HOJE));
	}

	@Test
	public void testUsuarioComPlanoVigenteNaoEBloqueado() {
		assertFalse(usuario(empresa(true, HOJE), false).bloqueadoPorPlano(HOJE));
	}
}
