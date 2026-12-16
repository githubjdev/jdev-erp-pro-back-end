package br.com.jdeverp.pro.model;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonIdentityReference;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

import br.com.jdeverp.pro.enums.TipoClienteFuncionario;
import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@JsonIdentityInfo(
	    generator = ObjectIdGenerators.PropertyGenerator.class,
	    property = "id"
)
@JsonIdentityReference(alwaysAsId = true)
@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "cliente_funcionario", uniqueConstraints = {
		@UniqueConstraint(name = "unique_pessoa_usuario", columnNames = {"usuario_id","pessoa_id"}),
		@UniqueConstraint(name = "unique_usuario", columnNames = {"usuario_id"}),
		@UniqueConstraint(name = "unique_pessoa", columnNames = {"pessoa_id"})
})
@SequenceGenerator(name = "seq_cliente_funcionario", sequenceName = "seq_cliente_funcionario", allocationSize = 1, initialValue = 1)
public class ClienteFuncionario extends EntidadeBase {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_cliente_funcionario")
	@ToString.Include
	private Long id;

	@Version
	private Long version;
	
	@NotNull(message = "Informe o tipo de relação com a pessoa")
	@Column(nullable = false, name = "tipo_cliente_funcionario")
	@Enumerated(EnumType.STRING)
	@ToString.Include
	private TipoClienteFuncionario tipoClienteFuncionario;
	
	
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "usuario_id", 
    			nullable = true, 
    			foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, 
             name = "usuario_fk"))
	private Usuario usuario;
	
	@NotNull(message = "A pessoa deve ser informada para criar o cadastro")
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pessoa_id", 
    			nullable = false, 
    			foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, 
             name = "pessoa_fk"))
	private Pessoa pessoa;
	
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "empresa_id", 
	        nullable = false, 
	      foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, 
	                                name = "empresa_fk"))
	private Empresa empresa;

}
