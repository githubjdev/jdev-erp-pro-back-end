package br.com.jdeverp.pro.model;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "role", uniqueConstraints = { 
		@UniqueConstraint(columnNames = "acesso", name = "unique_acesso") 
})
@SequenceGenerator(name = "seq_role", sequenceName = "seq_role", allocationSize = 1, initialValue = 1)
public class Role extends EntidadeBase implements GrantedAuthority {


	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_role")
	@ToString.Include
	private Long id;

	@Version
	private Long version;

	@NotBlank(message = "Acesso deve ser informado")
	@Column(nullable = false)
	@ToString.Include
	private String acesso;

	/*Nome do acesso*/
	@Override
	public @Nullable String getAuthority() {
		return this.acesso;
	}
	
	public void setAcesso(String acesso) {
		this.acesso = acesso != null ? acesso.toUpperCase(): "";
	}
	
	
}
