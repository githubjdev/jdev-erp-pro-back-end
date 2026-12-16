package br.com.jdeverp.pro.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.jdeverp.pro.model.PedidoStatusHistorico;

@Repository
public interface PedidoStatusHistoricoRepository extends JpaJdevRepository<PedidoStatusHistorico, Long> {

	@Query("select h from PedidoStatusHistorico h where h.pedido.id = :idPedido and h.empresa.id = :idEmpresa order by h.dataHora, h.id")
	List<PedidoStatusHistorico> listarDoPedido(@Param("idPedido") Long idPedido, @Param("idEmpresa") Long idEmpresa);
}
