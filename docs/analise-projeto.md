# Análise técnica — Jdev ERP Pro (back-end)

Escopo: `jdev-erp-pro-back-end-dev/`. Atualizada em 2026-10-28.
Este documento traz só o que não está em outro lugar:
- convenções do dia a dia: `CLAUDE.md` e `.claude/rules/`;
- estrutura, módulos e segurança: `docs/arquitetura.md`;
- dúvidas em aberto: `docs/pendencias.md` (Pn).

## 1. Build
- **Maven sem wrapper.** O Maven 3.9.11 está em `C:\apache-maven-3.9.11`.
- **Versões:** Java 25 (`java.version` e `maven.compiler.source/target`) e Spring Boot 4.0.6 (parent). Packaging `jar`.
- **Repositório:** dois projetos Maven independentes, sem POM pai: `-dev` e `-pro` (P2).
- **`JAVA_HOME`:**
  - O da máquina aponta para o JDK 17; o JDK 25 está em `C:\Program Files\Java\jdk-25.0.3`.
  - Para o Claude, o JDK 25 vem do `env` de `.claude/settings.local.json`, que só vale a partir da sessão seguinte.
- **Lombok:** sem `-Dmaven.compiler.proc=full`, a compilação dá 200 erros `cannot find symbol`. A partir do JDK 23 o annotation processing implícito vem desligado, e o `pom.xml` não configura `annotationProcessorPaths`.
- **Main estática (desde 2026-11-12):**
  - A main era `void main(String[] args)`, uma main de instância do Java 25. Com ela, `mvn package` e `spring-boot:run` falhavam com `Unable to find main class`.
  - O `JarLauncher` do Spring Boot 4.0.6 também a chama por reflexão como método estático, então ela voltou a `public static void main`.
  - Agora `mvn -Dmaven.compiler.proc=full -DskipTests package` gera o JAR, e ele roda com `java -jar` (`docs/Flyway.md` §11).
- **Como roda hoje:** pela IDE (P1) ou por `java -jar`.

## 2. Dependências
- **Starters:** `data-jpa`, `security`, `webmvc`, `validation`, mais os starters de teste correspondentes. Com eles vêm JUnit 5, Mockito, AssertJ e spring-security-test.
- **Outras:**
  - `postgresql`;
  - Lombok;
  - `jjwt` 0.12.7;
  - `commons-collections4` 4.5.0;
  - `jackson-datatype-jsr310` **2.13.5 fixo**: é Jackson 2, enquanto o Boot 4 usa Jackson 3. O `ObjectMapperUtil` usa `com.fasterxml.jackson` (P8);
  - `HikariCP` **4.0.3 fixo**, numa alteração ainda não commitada: sobrescreve a versão gerenciada pelo Boot e já viria pelo starter;
  - `spring-boot-starter-flyway` e `flyway-database-postgresql` (Flyway 11.14.1, versão do Boot), desde 2026-11-12. Ver `docs/Flyway.md`.
- **Não usa:** MapStruct, Liquibase, springdoc, Testcontainers (não há Docker na máquina), H2, devtools, spring-session.
- **Funções SQL no Hibernate:** `config/PostgreSQLFunctionContributor` registra `unaccent`, `similarity`, `word_similarity` e `strict_word_similarity`.
  - `unaccent` está ativa no banco dev.
  - Nenhuma query usa as funções de `pg_trgm`.

## 3. Pacote e camadas
Base `br.com.jdeverp.pro`, organizada por camada. Ver `CLAUDE.md` (Estrutura) e `docs/arquitetura.md` §2 e §4.
- **Fora do scan:** `br.jdev.estoque.erp.multitanent.EmpresaContext` está fora do `@ComponentScan`, não vira bean e não é usada.

## 4. Módulos
Ver `docs/arquitetura.md` §2 e §3: 6 módulos, 14 controllers e 202 endpoints.

## 5. Banco e configuração
- **`application.properties`:** só `spring.profiles.active=${SPRING_PROFILES_JDEV_ERP_PRO:dev}`. A variável está documentada em `documentação/1 - Documentação`.
- **Perfis:**
  - `application-dev.properties` e `application-prod.properties` ainda não estão commitados e têm segredos em texto.
  - O prod é uma cópia do dev (P3).
  - Não existe perfil `test`.
- **Flyway (desde 2026-11-12):** as migrações de `src/main/resources/db/migration/` rodam na subida, antes do Hibernate. Ver `docs/Flyway.md`.
  - Os scripts antigos de `src/main/webapp/db_sql_versionamento/` viraram migrações:
    - `V1_INIT.sql` → `V20261112_161000__carga_inicial.sql`;
    - `V2_PESSOA_DOCUMENTO_POR_TIPO.sql` → `V20261112_162000__pessoa_documento_por_tipo.sql`.
  - Entrou antes delas a `V20261112_160000__criacao_estrutura_inicial.sql`, a estrutura que antes só o Hibernate criava.
  - A carga inicial continua sendo um seed destrutivo:
    - desliga triggers e apaga plano, empresa e pessoa;
    - recria o CHECK `plano_valor_mensal_check`;
    - insere 2 planos, a empresa 1, 30 categorias, `ROLE_USER` e `ROLE_ADMIN`.
    - Agora tem uma trava: só roda com essas tabelas vazias, ou seja, num banco novo.
  - Banco anterior ao Flyway recebe baseline automático, conferido por `config/VerificacaoBaselineFlyway`.
- **`ddl-auto=update` nos dois perfis:** continua, e roda depois do Flyway (P22).
- **Hikari e JPA:** pool de até 15 conexões, `auto-commit=false`, `open-in-view=false` (desde 2026-11-11; ver `docs/arquitetura.md`, Transações).
- **Banco local:** PostgreSQL 18, serviço `postgresql-x64-18`, porta 5433. Também existe um serviço `postgresql-9.5` (P5).

## 6. Segurança
Ver `docs/arquitetura.md` §5 e o `CLAUDE.md`. O ponto específico desta análise:
- `spring.security.user.name/password` estão definidos, mas provavelmente sem efeito, porque o projeto já tem um `UserDetailsService` próprio (P6).

## 7. Padrões de código
Ver o `CLAUDE.md` (Convenções) e `.claude/rules/`.

## 8. Testes
- **Existentes:**
  - `contexto/TestContextoSpring`: base dos testes com Spring e rollback, com `@SpringBootTest`, `@AutoConfigureMockMvc(addFilters = false)`, `@Transactional` e `@TestPropertySource("classpath:application.properties")`;
  - `contexto/TestContextoRepository` (desde 2026-11-12): estende a anterior, com fábricas de registros na empresa 1 e `EMPRESA_INEXISTENTE` para conferir o filtro por empresa;
  - `contexto/TestContextoApi`: base dos testes de API (controllers e autenticação), com filtros ligados, login real, `open-in-view=false` e sem `@Transactional`. Cada classe cria e apaga a sua empresa de teste. `conferirPaginado(url)` testa os `/paginado`;
  - `repository/Test*Repository` (15 classes): cada `@Query` de cada repository, com o caso positivo e a mesma consulta em outra empresa. `TestJpaJdevRepositoryImpl` cobre a base: paginação, ordenação inválida, total, busca por id e ids, os métodos do Spring Data bloqueados em entidade com empresa e liberados em entidade global;
  - `controller/Test*Controller` (14 classes) e `security/TestJwtFilter`: cobrem os 202 endpoints e as respostas 401 do token;
  - `service/Test*Service` (17 classes): unitários com Mockito de todos os métodos públicos e de todas as `MsgApiException`. Sozinhos, cobrem 100% das linhas e dos ramos dos services;
  - unitários de apoio: `exception/TestGlobalExceptionHandler`, `util/TestExceptionUtil`, `util/TestObjectMapperUtil`, `util/TestDtoUtil`, `security/TestJwtAccessDeniedHandler`, `security/TestUsuarioAutenticado`, `model/TestUsuario`, `model/TestRole`, `enums/TestEnums` e `validator/TestRepositoryEmpresaValidator`;
  - `enums/TestEnumsNoBanco`: os valores de cada enum iguais aos do CHECK da coluna no banco;
  - `security/TestPermissoesAdmin`: os 50 endpoints da área de administração com um usuário comum (403), incluindo a exclusão em lote. Também a consulta da própria empresa, a troca de senha e a ordenação;
  - `service/TestSessaoHibernate`: services chamados direto, com sessão real e sem transação no teste. Confere que não há `LazyInitializationException` nos DTOs nem em `toString`/`equals`/`hashCode` das entidades fora da sessão;
  - `security/TestIsolamentoExclusaoEmLote` e `repository/TestJpaJdevRepositoryImpl`: a exclusão em lote, mesmo feita pelo admin, não toca em registro de outra empresa;
  - `model/TestEntidadeBase`, `model/TestPessoa` e `security/TestJwtFilterUnitario`: unitários, sem banco;
  - Flyway (desde 2026-11-12), em bancos temporários `jdev_flyway_teste_*` criados e apagados por `contexto/BancoTemporarioTeste`:
    - `config/TestMigracoesFlyway`: banco vazio, reexecução, migração nova, checksum, migração inválida, trava da carga inicial, nomes, e estrutura igual à do banco dev, que é só lido;
    - `config/TestVerificacaoBaselineFlyway`: baseline em banco existente e as recusas;
    - `app/TestJDevERPPROApplication`: a aplicação inteira subindo em banco vazio, existente e divergente, duas vezes, e com migração inválida.
    - Detalhes em `docs/Flyway.md` §14.
- **Resultado:** `mvn -Dmaven.compiler.proc=full test` roda 1038 testes em cerca de 1 min 30 s, com `BUILD SUCCESS` (2026-11-12).
- **Cobertura (JaCoCo 0.8.14 pela linha de comando, comando em `.claude/rules/testes.md`):**
  - 99,5% das linhas e 100% dos ramos (antes, em 2026-11-12: 86,9% e 72,9%).
  - Fora: a `main` (validada pelo `java -jar`), o `EmpresaContext` (código morto), os construtores implícitos das classes utilitárias, e o `deleteAll()`/`deleteAllInBatch()` sem filtro em entidade global, que apagariam todos os planos ou roles.
- **Banco:**
  - Os testes usam o banco dev real. Os de repository usam o seed (empresa 1) e fazem rollback; os de API gravam numa empresa de teste e apagam tudo no final.
  - Os do Flyway usam bancos temporários.
  - `src/test/resources/db/migracao-teste/` guarda migrações que só existem para os testes.

## 9. Comandos
Ver `CLAUDE.md` (Comandos).

## 10. Pontos de atenção (dívidas registradas, não corrigidas)

**Segurança e multiempresa**
- **Injeção de JPQL:** resolvida em 2026-11-11. O `sort` da paginação só aceita o nome de um campo simples da entidade (`JpaJdevRepositoryImpl.validarCampoOrdenacao()`).
- **Escalada de privilégio:** resolvida em 2026-11-11 (P9 e P10). A área de administração exige `ROLE_ADMIN` no controller (`@PreAuthorize`) e no service (`regras-negocio.md`, "Autorização da área de administração").
- **Exclusão em lote:** resolvida em 2026-11-11 (P21). Os `deletarTodos` e `deletarTodosPorIds` são só de `ROLE_ADMIN` e, mesmo para o admin, só apagam na empresa logada; os deletes em lote do Spring Data sem empresa são bloqueados no `JpaJdevRepositoryImpl`.
- **`/api/admin/**` sem uso:** protegido no `SecurityConfig`, mas nenhuma rota usa esse prefixo; a área admin é protegida por `@PreAuthorize`.
- **CORS aberto:** `allowedOriginPattern("*")` com `allowCredentials=true`.
- **Segredos expostos:**
  - em texto nos `.properties` e no histórico do git (`application.properties` até o commit `aed3214`);
  - há uma senha em comentário em `JDevERPPROApplication.configTimeZone()`.
- **Erro no `JwtFilter`:** resolvido em 2026-11-11 (P7). Token recusado responde 401 com o motivo; erro inesperado, 500 pelo `GlobalExceptionHandler` (`arquitetura.md` §4).

**Banco e configuração**
- **`ddl-auto=update` nos dois perfis:** desde 2026-11-12, o Flyway versiona a estrutura, mas o `update` continua e pode criar coluna ou tabela fora das migrações. Trocar por `validate` é a P22.
- **Banco de produção sem Flyway:** o `-pro` já tem o Flyway (2026-11-12), mas o banco `jdev-erp-pro-prod` não foi adotado. Ele não tem o V2 e tem as uniques `unique_sku` e `unique_inscricao_estadual`, que o dev não tem (P23).
- **Prod igual ao dev:** o `application-prod.properties` é cópia do dev.
- **Propriedades obsoletas ou sem efeito:**
  - `spring.http.encoding.*`, `spring.resources.*`, `server.tomcat.max-threads`;
  - `logging.file.max-history`, `logging.file.total-size-cap`, `logging.file.clean-history-on-start`;
  - `spring.datasource.platform`, `spring.datasource.dbcp2.*`;
  - `spring.devtools.*`, `spring.session.jdbc.*`;
  - `hibernate.cache.redisson.*` e `JCacheRegionFactory`;
  - `spring.jpa.database-platform=PostgreSQL9Dialect`.
- **Overriding de beans:** `spring.main.allow-bean-definition-overriding=true` esconde conflitos.
- **Mensagens de erro:** os `server.error.include-*` estão comentados.

**Código**
- **Entidades na entrada:** os controllers recebem entidades JPA (a saída já é DTO), o que abre espaço para mass assignment.
- **Transações:** os repositories usam `jakarta.transaction.Transactional`, não o do Spring.
- **Código morto e nomes enganosos:**
  - `EmpresaContext` é código morto;
  - `ConfiguracaoProducao` está anotada com `@Profile("dev")` e usa `System.out`.
- **Status HTTP inadequados:**
  - `ConstraintViolationException` devolvia 500 e agora devolve 400 (corrigido na auditoria de 2026-12-16, `GlobalExceptionHandler`);
  - erro inesperado devolvia a mensagem técnica ao cliente; agora devolve texto genérico e o detalhe fica só no log (corrigido em 2026-12-16);
  - caminho inexistente devolvia 500; agora 404 (`NoResourceFoundException`, corrigido em 2026-12-16);
  - criar devolve 200, não 201.
- **Concorrência e log:**
  - não há `@Version` nas entidades. Mitigado em 2026-12-16: `ProdutoService.atualizar` e `PedidoService.atualizar`/`atualizarComItens` travam a linha (`PESSIMISTIC_WRITE` + `refresh`) antes de ler o estoque ou o status. Evita que uma edição sobrescreva baixa ou movimentação concorrente.
- **`toString()`/`equals()` das entidades:** resolvido em 2026-11-11. O `@Data` saiu, e as entidades estendem `model/EntidadeBase`.
  - O `toString` lista só os campos simples, sem dados sensíveis.
  - O `equals`/`hashCode` é pelo id e não carrega proxy LAZY.
- **Achados dos testes de 2026-11-12:**
  - `ExceptionUtil.getMensagemAmigavel` usava a mensagem do banco como formato do `String.format`: um `%` no valor de uma unique (ex.: "50% off") virava 500. **Corrigido** (concatenação) e coberto por `TestExceptionUtil`.
  - `UsuarioService.deleteAll` (`DELETE /api/usuario/deletar-todos`) não soltava o `cliente_funcionario.usuario_id` e apagaria o admin logado. **Resolvido** com a decisão da P25 (`regras-negocio.md`, regras 31a a 31e).
  - `UsuarioService.salvar` respondia "A senha deve ter mais de 5 caracteres." mas aceita exatamente 5. **Corrigida a mensagem**: "A senha deve ter no mínimo 5 caracteres."
  - `RoleService.atualizar` gravava o objeto do request sem conferir se o acesso existia (um id inexistente criaria outro acesso). **Corrigido**: edita o registro do banco ou recusa.
  - `RepositoryEmpresaValidator` não exige o `motivo` do `@IgnoreEmpresaId` nem respeita `ignorar = false`. **Decidido manter** (2026-11-12): a anotação só serve para pular a conferência do `empresa.id`; o `motivo` é convenção, não é validado.
  - `ObjectMapperUtil` é um bean singleton com estado mutável (`parser`) em `jsonParaHashMap`/`valorAtributo`. Hoje nenhum código de produção usa esses métodos. **Decidido** (2026-11-12): onde o código precisar de um ObjectMapper, use o bean `ObjectMapperUtil` (convenção no `CLAUDE.md`).
  - `TipoPessoa.FISICA` tinha a descrição "Fisíca". **Corrigido** para "Física".

**Repositório**
- **Módulos duplicados:** `-dev` e `-pro` são quase iguais e não têm POM pai (P2). Toda mudança no `-dev` tem de ser copiada à mão para o `-pro`; a última vez foi em 2026-11-12, com todo o trabalho até essa data (Flyway, testes e P25).
- **Logs soltos:** `*.log` e `*.log.*.gz` são gerados na raiz do módulo. Desde a otimização, estão no `.gitignore` da raiz.
