package br.com.jdeverp.pro.model;

import java.time.LocalDateTime;

import br.com.jdeverp.pro.enums.StatusPedido;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/* Uma mudança de status do pedido, com quem fez, quando e o motivo (P19). Não é editada nem apagada pela API. */
@Getter
@Setter
@Entity
@Table(name = "pedido_status_historico")
@SequenceGenerator(name = "seq_pedido_status_historico", sequenceName = "seq_pedido_status_historico", allocationSize = 1, initialValue = 1)
public class PedidoStatusHistorico extends EntidadeBase {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_pedido_status_historico")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pedido_id", nullable = false,
			foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, name = "pedido_status_historico_pedido_fk"))
	private Pedido pedido;

	/* Nulo só na criação do pedido */
	@Enumerated(EnumType.STRING)
	@Column(name = "status_anterior", length = 40)
	private StatusPedido statusAnterior;

	@Enumerated(EnumType.STRING)
	@Column(name = "status_novo", nullable = false, length = 40)
	private StatusPedido statusNovo;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "usuario_id", nullable = false,
			foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, name = "pedido_status_historico_usuario_fk"))
	private Usuario usuario;

	@Column(name = "data_hora", nullable = false)
	private LocalDateTime dataHora;

	@Column(columnDefinition = "text")
	private String motivo;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "empresa_id", nullable = false,
			foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, name = "pedido_status_historico_empresa_fk"))
	private Empresa empresa;
}
