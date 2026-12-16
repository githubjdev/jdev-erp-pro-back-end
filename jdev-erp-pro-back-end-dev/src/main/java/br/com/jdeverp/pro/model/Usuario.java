package br.com.jdeverp.pro.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "usuario", uniqueConstraints = {
		@UniqueConstraint(name="unique_cliente_funcionario", columnNames = {"cliente_funcionario_id"}),
		@UniqueConstraint(name="unique_login", columnNames = {"login"}),
		@UniqueConstraint(name="unique_senha", columnNames = {"senha"})
})
@SequenceGenerator(name = "seq_usuario", sequenceName = "seq_usuario", allocationSize = 1)
public class Usuario extends EntidadeBase implements UserDetails {

	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_usuario")
	@ToString.Include
	private Long id;

	@Version
	private Long version;
	
	@JsonIgnore
	@NotBlank(message = "Login deve ser informado")
	@Column(nullable = false, unique = true)
	@ToString.Include
	private String login;
	
	@JsonIgnore
	@NotBlank(message = "Senha deve ser informado")
	@Column(nullable = false, unique = true)
	private String senha;
	
	/*NOT NULL no banco (V20261112_220700); nulo vira false no UsuarioService*/
	@JsonIgnore
	@ToString.Include
	@Column(nullable = false)
	private Boolean liberado = true;
	
	@JsonIgnore
	@Column(columnDefinition = "text")
	private String refreshToken;
	
	@JsonIgnore
	@Column(columnDefinition = "text")
	private String tokenSessao;
	@JsonIgnore
	private Integer tentativasLoginFalhas = 0;

	/*Bloqueio por senhas erradas: até este momento a conta não aceita login. Nulo = sem bloqueio*/
	@JsonIgnore
	private LocalDateTime bloqueadoAteLogin;

	
	@NotNull(message = "Cliente ou funcionário deve ser informado para cadastrar o usuário de acesso ao sistema")
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cliente_funcionario_id", nullable = false, 
	                     foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, 
	                           name = "cliente_funcionario_fk"))
	private ClienteFuncionario  clienteFuncionario;
	
	
	
	
	//Alex -> ROLE_ADMIN, ROLE_GERENTE
	@JsonIgnore
	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(name = "role_usuario",
	           uniqueConstraints = @UniqueConstraint(name="unique_role_user", 
	           columnNames = { "acesso_id", "usuario_id" }), /*Contraint de unicidade entre usuario e acesso*/
	           
	            joinColumns = @JoinColumn(name = "usuario_id",
	            foreignKey = @ForeignKey(name="usuario_fk")),   /*Representa a tabela de usuário e acesso*/
			
	            inverseJoinColumns = @JoinColumn(name="acesso_id",
	            foreignKey = @ForeignKey(name="acesso_fk"))
	            
	 )                  
	private List<Role> acessos = new ArrayList<Role>();
	
	
	/*Refere-se ao cadastro da empresa em multitanci*/
	@NotNull(message = "Empresa deve ser informado")
	@ManyToOne(fetch = FetchType.EAGER)
	@JoinColumn(name = "empresa_id", 
	        nullable = false, 
	      foreignKey = @ForeignKey(value = ConstraintMode.CONSTRAINT, 
	                                name = "empresa_fk"))
	private Empresa empresa;


	@JsonIgnore
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return this.acessos;
	}


	@JsonIgnore
	@Override
	public @Nullable String getPassword() {
		return this.senha;
	}


	@Override
	public String getUsername() {
		return this.login;
	}
	
	/*Plano inativo ou vencido bloqueia os usuários da empresa, menos o ROLE_ADMIN (P16, decidido em 2026-12-10)*/
	public boolean bloqueadoPorPlano(java.time.LocalDate hoje) {
		return !idAdmin() && empresa != null && !empresa.planoVigente(hoje);
	}

	@JsonIgnore
	@Override
	public boolean isEnabled() {
		/*liberado nulo conta como bloqueado (antes dava NullPointerException no login)*/
		return Boolean.TRUE.equals(liberado);
	}
	
	@JsonIgnore
	@Override
	public boolean isAccountNonExpired() {
		return true;
	}
	
	@JsonIgnore
	@Override
	public boolean isAccountNonLocked() {
		return true;
	}
	
	@JsonIgnore
	@Override
	public boolean isCredentialsNonExpired() {
		return true;
	}
	
	
	public boolean idAdmin() {
		
		if(this.acessos == null || this.acessos.isEmpty()) {
			return false;
		}
		
		return this.acessos.stream().anyMatch(a -> a.getAcesso().equals("ROLE_ADMIN"));
	}
	

}
