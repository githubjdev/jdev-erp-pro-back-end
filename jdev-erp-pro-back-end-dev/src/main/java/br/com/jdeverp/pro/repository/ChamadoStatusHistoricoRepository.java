package br.com.jdeverp.pro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.jdeverp.pro.model.ChamadoStatusHistorico;

@Repository
public interface ChamadoStatusHistoricoRepository extends JpaJdevRepository<ChamadoStatusHistorico, Long> {

	@Query("select h from ChamadoStatusHistorico h where h.chamado.id = :idChamado and h.empresa.id = :idEmpresa order by h.dataHora, h.id")
	List<ChamadoStatusHistorico> listarDoChamado(@Param("idChamado") Long idChamado, @Param("idEmpresa") Long idEmpresa);
}
