# Prontidão para produção (2026-12-16)

Checklist de subida do Jdev ERP Pro em produção. O que está marcado como **pronto** foi verificado
no `-dev`. O que está **bloqueado** depende de decisão ou de acesso que não foi dado nesta rodada.

Público: quem faz o deploy e quem implementa o front-end.

## 1. Estado do código (`-dev`)

| Item | Estado | Evidência |
|---|---|---|
| Build do JAR sem testes | **Pronto** | `mvn -Dmaven.compiler.proc=full -DskipTests package`: BUILD SUCCESS, `target/jdev-erp-pro-back-end-dev-0.0.1-SNAPSHOT.jar` |
| Suíte de testes | **Pronto** | `clean test`, JDK 25: 1185 testes, 0 falhas, 0 erros |
| Migrações Flyway | **Pronto no dev** | Versões até `V20261216_130000`. Aplicadas no dev. Não aplicadas em produção. |
| Autenticação e sessão | **Pronto** | Bloqueio de 5 tentativas, logout, troca de senha revoga sessão, mensagens de login sem enumeração (`docs/seguranca-autenticacao.md`) |
| Controle de concorrência | **Pronto** | `@Version` em 12 entidades; 409 em conflito; detalhes em `docs/integridade-dados.md` |

## 2. Bloqueios para subir em produção

Nada abaixo foi feito em produção. Os arquivos `application-prod.properties` e o banco
`jdev-erp-pro-prod` não foram acessados nem alterados.

| # | Bloqueio | Por que bloqueia | O que fazer |
|---|---|---|---|
| P-1 | **Segredo JWT** em `application-dev.properties` (`jwt.secret`). | Quem lê o repositório forja tokens. | Gerar um segredo novo só para produção e passar por variável de ambiente (`JWT_SECRET`). Confirmar que o `application-prod.properties` usa `${JWT_SECRET}` e não o valor do dev. |
| P-2 | **Banco de produção sem Flyway.** | A primeira subida precisa do baseline. | Subir com `SPRING_FLYWAY_BASELINE_VERSION=20261112.161000` (CLAUDE.md, P23). Sem isso, a subida é recusada e nada é gravado. |
| P-3 | **Migrações novas nunca rodaram em produção.** `V20261216_100000` (FKs compostas) pode falhar se houver dados cruzados entre empresas. | A verificação prévia foi feita só no dev (0 pares). | Diagnóstico somente leitura no banco de produção **antes** da subida: pares cruzados nas 23 FKs e duplicidades nas 8 UNIQUEs. Plano de reversão: `docs/integridade/rollback-V20261216_100000.sql`. |
| P-4 | **Backup antes da subida.** | Não há backup agendado nem teste de restauração no repositório. | `pg_dump -Fc` do banco de produção, com teste de restauração num banco temporário, antes de qualquer migração (`docs/Flyway.md`). |
| P-5 | **CORS aberto** (`allowedOriginPattern("*")` com `allowCredentials(true)`). | Qualquer origem acessa a API com credenciais. | Listar as origens do front de produção. Mudança em `SecurityConfig`: depende da sua autorização. |
| P-6 | **`ddl-auto=update` em produção** (P22). | O Hibernate pode alterar o schema sozinho. | Decisão sua: manter (dívida conhecida) ou trocar para `validate` depois que o Flyway estiver em dia. Não alterado. |
| P-7 | **Sem limite de tentativas por IP.** | O bloqueio atual é por conta. | Decisão de desenho (ver `docs/seguranca-autenticacao.md`, B1). |
| P-8 | **`-pro` desatualizado.** | O `-pro` é cópia do `-dev` e hoje não tem nenhuma das mudanças desta rodada. | Sincronizar código e migrações, mantendo os nomes do projeto. Só com seu pedido (CLAUDE.md). |

## 3. Efeitos para o front-end

O front precisa tratar estes pontos, senão a tela quebra ou confunde o usuário:

- **Versão (`version`):** enviar o `version` lido de volta em toda atualização. Sem ele: 400.
  Versão antiga: 409, pedindo para consultar de novo.
- **Logout:** chamar `POST /api/usuario/logout` ao sair, e apagar o token local.
- **Troca de senha:** depois do `alterarSenha`, a sessão cai. Mandar o usuário para o login.
- **Login:** tratar as mensagens `Login ou senha inválidos.` e
  `Muitas tentativas de senha erradas: a conta foi bloqueada por 15 minutos...`, ambas 401.
- **401 com "Sessão encerrada...":** tentar o refresh uma vez e, se falhar, voltar ao login.

## 4. Ordem sugerida para subir

1. Resolver P-1, P-4 e P-5 (segredo, backup, origens do CORS).
2. Diagnóstico somente leitura de P-3 no banco de produção. Resultado para você decidir.
3. Subir com `SPRING_FLYWAY_BASELINE_VERSION=20261112.161000` (P-2), com o backup feito.
4. Conferir `flyway_schema_history` e rodar os testes de API contra uma cópia do banco de produção,
   nunca contra a produção.
5. Só então liberar o front.

## 5. O que eu não fiz e por quê

- Não editei `application-prod.properties`: arquivo com segredos e fora do escopo permitido.
- Não toquei no banco `jdev-erp-pro-prod`: nenhuma migração, leitura ou escrita.
- Não sincronizei o `-pro`: exige seu pedido explícito.
- Não fiz commit nem push.
