# Segurança: autenticação, sessão e autorização

Auditoria de segurança do back-end do Jdev ERP Pro (2026-12-16). Escopo desta rodada: login,
logout, sessão (JWT), troca de senha, enumeração de usuários e mapa de endpoints. Não é uma
declaração de segurança absoluta: os itens em aberto estão na seção 6.

Público: quem mantém o back-end e quem vai implementar o front-end.

## 1. Arquitetura de autenticação (como está)

| Peça | Onde | Papel |
|---|---|---|
| `SecurityConfig` | `security/` | Filtro stateless, CSRF desligado (API com Bearer, sem cookie), CORS, `permitAll` só em login, refresh e handshake do WebSocket. `/api/admin/**` exige `ROLE_ADMIN`. |
| `JwtFilter` | `security/` | Lê `Authorization: Bearer`, confere assinatura e tipo (`access`), confere o token gravado na sessão (`existsByTokenParaUser`), carrega o usuário e a empresa. Token recusado vira 401 pelo `JwtAuthenticationEntryPoint`. |
| `JwtService` | `service/` | Gera access (15 min) e refresh (8 h). Claims: `sub`, `usuarioId`, `empresaId`, `login`, `type`. Sem dados pessoais nem permissões. |
| `UsuarioService.login` | `service/` | Confere credenciais, estados da conta e grava o par de tokens em `usuario.token_sessao` e `usuario.refresh_token`. |
| `UsuarioService.renovarToken` | `service/` | Rotação do refresh. Reuso de refresh antigo zera a sessão (P28). |
| `UsuarioService.logout` | `service/` | Zera `token_sessao` e `refresh_token` do próprio usuário. |
| `UsuarioService.alterarSenha` | `service/` | Troca a senha e zera a sessão (token e refresh). |
| `AutenticacaoWebSocket` | `security/` | Autentica o CONNECT STOMP com o mesmo token e revalida a sessão a cada frame. |

Sessão única por usuário: o login novo grava novos tokens e o anterior deixa de valer
(`TestJwtFilter.testTokenDeSessaoAnteriorNaoValeDepoisDeNovoLogin`).

## 2. Fluxo de login

1. `POST /api/usuario/login` com `login` e `senha` (público).
2. Busca o usuário pelo login. **Se não existe, a senha ainda passa pelo BCrypt** (contra um hash
   aleatório gerado uma vez), para o tempo de resposta não revelar o login.
3. Se a conta está em bloqueio por tentativas (`usuario.bloqueado_ate_login` no futuro), recusa
   sem conferir a senha: `Muitas tentativas de senha erradas: a conta foi bloqueada por 15 minutos.
   Tente de novo depois.` (401).
4. Confere a senha. Login inexistente ou senha errada devolvem **a mesma mensagem**:
   `Login ou senha inválidos.` (401). Cada senha errada numa conta existente soma 1 em
   `usuario.tentativas_login_falhas`. Na **5ª** senha errada seguida, a conta é bloqueada por 15 min
   (`bloqueado_ate_login`) e o contador zera; essa 5ª resposta já é a mensagem de bloqueio.
   Senha certa zera o contador e o bloqueio.
5. Só com a senha correta são checados, nesta ordem: conta liberada, empresa não bloqueada,
   plano ativo e não vencido. Essas mensagens (401) só aparecem para quem provou a senha.
6. Gera access e refresh, grava na sessão e devolve os dois.

**Bloqueio por tentativas (migração `V20261216_130000`):** 5 senhas erradas seguidas em uma conta
bloqueiam o login dela por 15 minutos. O bloqueio dura o prazo, sem ação do admin; quando vence,
a conta volta a entrar sozinha. Limite e prazo estão em `UsuarioService`
(`LIMITE_TENTATIVAS_LOGIN` e `MINUTOS_BLOQUEIO_LOGIN`). A contagem é uma instrução SQL atômica
(`UsuarioRepository.registrarFalhaLogin`), e a falha é gravada mesmo com a resposta de erro, por
causa do `noRollbackFor` no `login`.

Consequências conhecidas:
- **Bloqueio por login, não por IP.** Quem erra 5 vezes trava a conta da vítima por 15 min
  (negação de serviço contra um usuário). Contador por IP (com proxy confiável) é o passo seguinte.
- A mensagem de bloqueio aparece só para contas existentes, depois de 5 erros. Quem tenta 5 logins
  descobre se a conta existe. Aceito como troca pelo aviso ao usuário legítimo.

Antes desta rodada a ordem era diferente: "Usuário não encontrado." e "Senha digitada é inválida."
separavam os dois casos, e "Usuário bloqueado" aparecia antes da senha. Qualquer um sabia se um
login existia e se estava bloqueado, sem a senha.

## 3. Logout, troca de senha e revogação

- `POST /api/usuario/logout` (autenticado): zera a sessão do próprio usuário. O token deixa de
  valer na próxima requisição (401 com "Sessão encerrada ou substituída..."). Coberto por
  `TestJwtFilter.testLogoutEncerraATokenNaHora`.
- `POST /api/usuario/alterarSenha`: depois de trocar a senha, zera a sessão. **Efeito para o
  front-end: após trocar a senha, o usuário precisa fazer login de novo.** Coberto por
  `TestJwtFilter.testTrocaDeSenhaEncerraSessaoAnterior`.

## 4. Mapa de endpoints

**Públicos (sem token):** `POST /api/usuario/login`, `POST /api/usuario/refresh`, handshake
`/ws` e `/ws/**` (a autenticação é no CONNECT STOMP).

**Autenticados (qualquer usuário logado da empresa):** `@PreAuthorize("isAuthenticated()")` na classe
de quase todos os controllers (categoria, chamado, cliente/funcionário, dashboard, item de pedido,
mensagem, movimentação de produto, pedido, pessoa, produto, usuário em consulta).

**Só `ROLE_ADMIN`:** `/api/plano/**`, `/api/role/**`, `/api/roleUsuario/**`, `/api/empresa` (salvar,
atualizar, deletar), cadastro/edição/exclusão de usuário (`/api/usuario/salvar`, `/atualizar`,
`/deletar/{id}`, `/deletar-todos`), e as operações de exclusão em lote e de alteração de dados
sensíveis marcadas com `hasAuthority('ROLE_ADMIN')` nos controllers.

**Pedido:** mudança de status liberada para `ROLE_ADMIN`, `ROLE_VENDEDOR` e `ROLE_GERENTE`
(`PedidoController`).

Cada service também confere `usuarioLogadoService.isAdmin()` nas operações administrativas, além
do `@PreAuthorize` do controller (regra P9/P10 de `.claude/rules/seguranca.md`).

## 5. Proteções existentes e verificadas

| Proteção | Evidência |
|---|---|
| Senha com BCrypt (`SecurityConfig#passwordEncoder`) | `alterarSenha` e `salvar` usam `encode`/`matches`. |
| Senha nunca sai na resposta | `Usuario.senha` com `@JsonIgnore`; `UsuarioDto` devolve `***Ocultada***`; `converterParaDto` não copia a senha. |
| Tokens nunca saem na entidade | `tokenSessao` e `refreshToken` com `@JsonIgnore`. |
| Token de sessão antigo recusado | `TestJwtFilter` (sessão substituída). |
| Token expirado, falsificado, sem tipo `access` recusado | `TestJwtFilter` (expirado, outra chave, token de refresh no lugar do de acesso). |
| Refresh reusado encerra a sessão | `TestUsuarioService` e teste de integração do refresh (P28). |
| Usuário/empresa bloqueados valem na hora | `TestJwtFilter` (testes 13 e 14). |
| Alteração de senha exige a senha atual | `alterarSenha` confere `senhaAtual`; usuário comum só troca a própria. |
| Erro interno não vaza detalhe | `GlobalExceptionHandler`: 500 genérico. |
| Log sem credencial | `JwtFilter` loga só o motivo, sem o token. Login recusado loga só "credenciais inválidas", sem o login. |

## 6. Vulnerabilidades e riscos

### Corrigidas nesta rodada

| ID | Risco | Gravidade | Correção | Teste |
|---|---|---|---|---|
| A1 | Enumeração de usuários no login: mensagens diferentes para login inexistente e senha errada, e tempo de resposta diferente. | P1 | Mesma mensagem e BCrypt também para login inexistente. | `TestUsuarioService.testLoginUsuarioNaoEncontrado`, `TestJwtFilter.testLoginUsuarioInexistente`, `testLoginSenhaErrada` |
| A2 | Bloqueio de conta e de empresa revelados sem a senha. | P1 | Estados da conta só são checados depois da senha. | `TestJwtFilter.testLoginComSenhaErradaEmContaBloqueadaNaoRevelaOBloqueio` |
| A3 | Sem logout: o token ficava válido até expirar (até 8 h pelo refresh). | P1 | `POST /api/usuario/logout` zera a sessão. | `TestJwtFilter.testLogoutEncerraATokenNaHora`, `TestUsuarioService.testLogoutEncerraSessaoDoUsuarioLogado` |
| A4 | Trocar a senha não derrubava a sessão existente (o atacante com token continuava dentro). | P1 | `alterarSenha` zera token e refresh. | `TestJwtFilter.testTrocaDeSenhaEncerraSessaoAnterior`, `TestUsuarioService.testAlterarSenha` |
| A5 | Sem limite de senhas erradas: brute force contra uma conta sem freio. | P1 | 5 erros seguidos bloqueiam a conta por 15 min (migração `V20261216_130000`). | `TestJwtFilter.testContaBloqueadaAposCincoSenhasErradas`, `testAcertoAntesDoLimiteZeraAContagem`; `TestUsuarioService.testQuintaSenhaErradaBloqueiaAConta`, `testLoginBloqueadoPorTentativasNaoConfereSenha`, `testBloqueioVencidoNaoImpedeLogin` |

### Em aberto (decisão sua ou trabalho maior)

| ID | Risco | Gravidade | Recomendação |
|---|---|---|---|
| B1 | **Parcialmente resolvido.** Há bloqueio de 15 min por login após 5 senhas erradas (seção 2). Falta o limite por IP, que ataca credential stuffing contra muitos logins. | P1 | Limite por IP com contador em banco ou em memória. IP só de proxy confiável, nunca `X-Forwarded-For` direto do cliente. |
| B2 | **Segredo JWT em texto no `application-dev.properties`** (`jwt.secret`). Quem lê o repositório forja tokens. | P1 | Trocar a chave e tirar do arquivo: `jwt.secret=${JWT_SECRET}`. Nenhuma alteração feita: `application-*.properties` com segredos não é editado sem sua autorização, e o prod está fora do escopo. |
| B3 | **CORS com `allowedOriginPattern("*")` e `allowCredentials(true)`.** Qualquer origem é aceita com credenciais. | P1 | Listar as origens do front-end em propriedade. Não alterado: CORS só muda com sua autorização (`.claude/rules/seguranca.md`). |
| B4 | **Refresh token guardado em texto puro** no banco (`usuario.refresh_token`). Quem lê o banco reaproveita a sessão. | P2 | Gravar só o hash SHA-256 do refresh. Mudança de modelo; não feita nesta rodada. |
| B5 | **Access e refresh voltam no corpo do JSON** e o front costuma guardar em `localStorage`. Um XSS na tela vira sequestro de sessão. | P2 | Refresh em cookie `HttpOnly; Secure; SameSite=Strict`. Depende do front. |
| B6 | **Senha mínima de 5 caracteres** (`salvar` e `alterarSenha`). | P2 | Subir para 8 com a regra de complexidade que você escolher. Afeta senhas novas, não as antigas. |
| B7 | **Sem trilha de auditoria de segurança** (login com sucesso, troca de permissão, troca de senha, bloqueio). Só há log de recusa de token. | P2 | Tabela de auditoria (migração nova) ou log estruturado. |
| B8 | **`spring.security.user.name/password=admin/admin`** em `application.properties`. Não está ativo (o `AuthenticationManager` próprio substitui o usuário padrão), mas é uma credencial fraca no arquivo. | P3 | Remover as duas linhas. Não feito por ser arquivo de configuração de ambiente. |
| B9 | **Sem recuperação de senha por e-mail.** Não há endpoint, então não há risco de token de recuperação. | info | Quando for implementar: token de uso único, validade curta, sem revelar se o e-mail existe, revogar sessões ao trocar. |
| B10 | **Sem `Content-Security-Policy`, `HSTS` ou `X-Frame-Options`.** API JSON, risco baixo; relevante se houver páginas HTML. | P3 | Cabeçalhos no `SecurityConfig` quando for preciso. |

### Não auditado nesta rodada

- IDOR em todos os endpoints com ID: parte coberta pelo isolamento por empresa (`empresa.id` em
  todas as queries, `RepositoryEmpresaValidator`) e pelos testes `TestPermissoesAdmin` e
  `TestIntegridadeMultiempresaBanco`. Não foi feita matriz completa de permissão por operação
  por registro (ex.: vendedor alterando pedido de outro vendedor da mesma empresa). Próximo passo.
- Upload e download de arquivos: não há endpoint de upload neste back-end (verificado por busca).
- Dependências: não rodei OWASP Dependency-Check (não há plugin no `pom.xml`).

## 7. Matriz de permissões (resumo)

| Perfil | Consultar | Incluir/alterar/excluir cadastros | Usuários e acessos | Plano/Empresa | Status do pedido |
|---|---|---|---|---|---|
| Anônimo | só login, refresh, WS | não | não | não | não |
| `ROLE_USER` (usuário comum) | dados da empresa | conforme regra do módulo | só a própria senha | não | não |
| `ROLE_VENDEDOR` | dados da empresa | conforme módulo | só a própria senha | não | sim |
| `ROLE_GERENTE` | dados da empresa | conforme módulo | só a própria senha | não | sim |
| `ROLE_ADMIN` (da empresa) | dados da empresa | sim | cadastro e acessos da empresa (P25) | ver empresa | sim |

"Conforme módulo": a regra exata por operação está em `docs/regras-negocio.md`. A matriz completa
por módulo e operação fica para a próxima rodada (seção 6, "Não auditado").

## 8. Testes desta rodada

Suíte inteira com `clean test`, JDK 25: **1185 testes, 0 falhas, 0 erros, BUILD SUCCESS**
(inclui as migrações Flyway, que aplicaram `V20261216_130000` no banco dev).

## 9. Riscos residuais

- Sem limite de tentativas (B1): credencial fraca continua vulnerável a tentativas automatizadas.
- Segredo JWT no repositório (B2) até ser trocado: qualquer um com acesso ao código forja tokens.
- CORS aberto (B3): reduz a proteção do navegador se a aplicação ganhar cookies no futuro.
