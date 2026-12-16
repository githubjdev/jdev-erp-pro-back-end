# Integridade, consistência e concorrência dos dados

Auditoria de 2026-12-16 sobre o `jdev-erp-pro-back-end-dev`. Escopo: camada de persistência (JPA/Hibernate, Spring Data, transações, Hikari), integridade referencial multiempresa, concorrência de estoque e pedido, migrações Flyway e backup. O projeto `-pro` não foi alterado. Nada foi commitado.

**Público:** quem mantém o back-end e vai decidir sobre produção.

## 1. Evidências desta rodada

| Verificação | Resultado |
|---|---|
| Suíte completa (`clean test`, JDK 25) | 1168 testes, 0 falhas, BUILD SUCCESS |
| Testes novos de concorrência (`TestConcorrenciaEstoqueBanco`) | 4 testes, todos passam, contra o PostgreSQL 18 real |
| Mutação: retirar o lock de produto (`ProdutoRepository.buscarPorIdsComLock`) | 2 testes falham: venda de última unidade `[OK, OK]` (esperado 1); seis vendas para três unidades `[OK ×6]` (esperado 3). Restaurado. |
| Mutação: retirar o lock de pedido (`PedidoService.alterarStatus`) | Baixa dupla falha: `[OK, OK]` (esperado 1). Restaurado. |
| Constraints compostas no dev | 23 FKs compostas presentes (`pg_constraint`) |
| Estoque negativo no dev | 0 produtos (a CHECK do banco já recusa) |

As mutações foram feitas num arquivo por vez, com cópia de segurança, e a comparação `cmp` confirmou a restauração.

## 2. Mapa da persistência

- **Entidades de negócio:** todas com `empresa_id NOT NULL`. Globais: `Plano`, `Empresa`, `Role`, `RoleUsuario`.
- **Versionamento otimista:** não existe `@Version` em nenhuma entidade. Atualizações fora dos caminhos com lock são *last write wins* (ver achado A3).
- **Locks pessimistas (`PESSIMISTIC_WRITE`):**
  - `ProdutoRepository.buscarPorIdsComLock`, ordenado por `id` (evita deadlock entre pedidos que tocam produtos em ordem diferente). Usado pela baixa, pelo estorno e pelo recebimento de estoque (`EstoquePedidoService`) e pela movimentação manual (`MovimentacaoProdutoService`).
  - Pedido: `lock` + `refresh` em `PedidoService.alterarStatus`, `atualizar`, `atualizarComItens` e `receberItens`.
  - Produto: `lock` + `refresh` em `ProdutoService.atualizar`.
- **Transações:** `open-in-view=false`; services com `@Transactional(readOnly = true)` na classe e `@Transactional` em quem grava.
- **Ordem de travamento:** em `alterarStatus`, pedido primeiro e produtos depois, ordenados por `id`. Não encontrei ciclo na revisão do código, mas isso não é garantido por teste (ver A6).

## 3. Configuração de conexão e JPA (revisão)

Valores em `application-dev.properties` e `application-prod.properties` (os dois perfis são iguais nestes pontos):

| Parâmetro | Valor | Avaliação |
|---|---|---|
| `spring.datasource.type` | HikariCP | ok |
| `maximum-pool-size` | 15 | adequado para o porte atual; cada requisição de escrita segura uma conexão durante o lock |
| `minimum-idle` | 3 | ok |
| `connection-timeout` | 30 s | ok |
| `leak-detection-threshold` | 15 s | ok para detectar transação presa |
| `auto-commit` | `false` | **explica** o achado de limpeza (ver seção 6, item T1) |
| `spring.jpa.hibernate.ddl-auto` | `update` | **dívida P22**: o Hibernate altera colunas no startup (ver M3) |
| `spring.jpa.database-platform` | `PostgreSQL9Dialect` | antigo para PostgreSQL 18; trocar exige teste de regressão, não alterado |
| `spring.datasource.dbcp2.*` | presentes | sem efeito: o tipo do pool é Hikari |
| `lock_timeout` / `statement_timeout` | não configurados | **risco**: um lock preso espera sem limite no banco (o Hikari só corta a espera por conexão). Recomendado, não aplicado (ver A5) |

**Observação de ambiente:** o perfil `prod` deste projeto aponta para `jdev-erp-pro-dev` (o banco de desenvolvimento). Isso não é o banco de produção do `-pro` (`jdev-erp-pro-prod`), mas precisa ser conhecido antes de qualquer subida com `prod` neste projeto.

## 4. Migrações desta rodada

### 4.1 `V20261216_100000__integridade_empresa_composta.sql`

- **Problema:** uma FK simples garante que a referência existe, mas não que ela seja da mesma empresa. Um item pode apontar para produto de outra empresa se a aplicação falhar em checar.
- **Justificativa:** a regra de isolamento (`CLAUDE.md`) depende hoje só do código. Chave composta `(coluna, empresa_id) → tabela(id, empresa_id)` faz o banco recusar a referência cruzada.
- **O que faz:**
  - 8 `UNIQUE (id, empresa_id)` nas tabelas referenciadas: `usuario`, `pessoa`, `pedido`, `produto`, `categoria`, `chamado`, `cliente_funcionario`, `movimentacao_produto`.
  - 23 FKs compostas.
  - Mantém `ON DELETE CASCADE` do histórico (`pedido_status_historico`, `chamado_status_historico`), senão apagar pedido ou chamado seria bloqueado.
- **Pré-condição verificada:** no dev, nenhum par cruza empresa (23 pares, 0 divergências), antes de criar as constraints.
- **Idempotência:** cada constraint é removida (`DROP ... IF EXISTS`) antes de recriada.
- **Impacto:** `ALTER TABLE` com varredura das tabelas para validar as FKs. Bloqueia escrita nas tabelas enquanto roda. Tabelas do dev são pequenas; em produção, **medir o tamanho antes**.
- **Risco:** médio. Uma linha existente que cruze empresa faz a migração falhar, sem gravar nada (transação do Flyway). Não há dado nesse caso no dev.
- **Teste:** `TestIntegridadeMultiempresaBanco` (item de outra empresa recusado; movimentação com produto de outra empresa recusada; mesma empresa aceita; apagar pedido com histórico funciona).
- **Rollback:** `docs/integridade/rollback-V20261216_100000.sql` (40 linhas: 23 `DROP` de FK e 8 de UNIQUE, mais 9 linhas de cabeçalho e comentários). Executar só com autorização, num banco de teste primeiro. Depois do rollback, remover a versão `20261216.100000` do `flyway_schema_history` só com aprovação, pois o Flyway não aceita reexecutar uma versão aplicada.
- **Implantação em produção:** **não executar sem autorização.** Antes: `pg_dump -Fc` do banco, medir tamanho das tabelas, rodar a migração em cópia do banco (ver `docs/Flyway.md` §12, cuidados com produção).

### 4.2 `V20261216_110000__dinheiro_numeric_2_casas.sql`

- **Problema:** `produto.preco`, `produto.preco_custo` e `plano.valor_mensal` eram `double precision`. Ponto flutuante não guarda centavos com exatidão (ex.: `0.1 + 0.2`).
- **Justificativa:** dinheiro vai em `numeric(19,2)`, `BigDecimal` na entidade. Estoque continua `double` (quantidade, não dinheiro).
- **SQL:**
  ```sql
  ALTER TABLE public.produto ALTER COLUMN preco TYPE numeric(19,2) USING round(preco::numeric, 2);
  ALTER TABLE public.produto ALTER COLUMN preco_custo TYPE numeric(19,2) USING round(preco_custo::numeric, 2);
  ALTER TABLE public.plano ALTER COLUMN valor_mensal TYPE numeric(19,2) USING round(valor_mensal::numeric, 2);
  ```
- **Impacto:** reescreve as tabelas `produto` e `plano`. Os valores atuais já têm 2 casas, então o `round` não muda dado (conferido no dev antes).
- **Risco:** baixo no dado, médio no operacional: a reescrita trava as tabelas durante a migração.
- **Rollback:** `ALTER TABLE ... ALTER COLUMN ... TYPE double precision` nas três colunas. Não perde dado (numeric(19,2) cabe em double), mas volta ao problema original.
- **Teste:** `TestIntegridadeMultiempresaBanco` (tipo `numeric` escala 2 no banco).

### 4.3 Como o Hibernate reverte essas colunas (M3)

Antes do `BigDecimal`, a entidade mapeava `double`. Com `ddl-auto=update`, o Hibernate alterou as colunas de volta para `double precision` no startup, mesmo com a migração já aplicada (observado na sessão). Por isso as entidades foram alteradas para `BigDecimal` com precisão 19/2.

**Estado atual (2026-12-16):** o dev está em `numeric(19,2)` nas três colunas, e a migração aparece como `success` no histórico. A suíte completa passou. **A causa exata da reversão observada na primeira execução não foi investigada**: a suíte inteira passou depois de `clean`, mas o risco continua com `ddl-auto=update`. Recomendação: conferir o tipo das colunas após cada subida da aplicação, até a dívida P22 ser resolvida.

## 5. Achados

| # | Achado | Severidade | Estado |
|---|---|---|---|
| A1 | Venda da última unidade podia vender duas vezes (sem lock de produto). | Alta | **Corrigido e coberto** (lock de produto já existia; agora testado com banco real) |
| A2 | Baixa dupla do mesmo pedido podia baixar estoque duas vezes. | Alta | **Corrigido e coberto** (lock de pedido + checagem de estado) |
| A3 | Sem `@Version`: edição concorrente de cadastros fora dos locks era *last write wins*. | Média | **Implementado** (seção 11). Protege só quem envia a versão que leu; cliente que não envia continua como antes. |
| A4 | Integridade cruzada entre empresas dependia só do código. | Alta | **Corrigido** pela migração 100000 |
| A5 | Sem `lock_timeout`: um lock preso no banco espera sem limite. | Média | **Aberto.** Recomendado `lock_timeout` no perfil; não aplicado (mudança de parâmetro de conexão, decisão sua). |
| A6 | Ordem de travamento (pedido → produtos, ordenado) revisada por leitura, não por teste de deadlock. | Baixa | Coberto só por leitura. Sem teste de deadlock. |
| A7 | Idempotência e outbox: não há integração externa de pagamento revisada nesta rodada. Duplo clique de mudança de status já é barrado pela máquina de estados (teste de baixa dupla). | Média | **Aberto (pendência documentada).** Não implementado. |
| A8 | Estoque negativo bloqueado pela CHECK do banco, além da aplicação. | — | Já existia; **coberto por teste** (`testBancoRecusaEstoqueNegativo`) |

## 6. Testes T1 a T4 (concorrência e integridade)

Classe: `src/test/java/br/com/jdeverp/pro/repository/TestConcorrenciaEstoqueBanco.java`.

- **Sem `@Transactional` no teste, de propósito.** As threads precisam enxergar dados commitados. A classe base `TestContextoRepository` tem rollback e não serve aqui.
- **Dados:** empresa 1 (`EMPRESA_ID`), com uma marca única por execução em todos os nomes. Limpeza no `@AfterAll`, em **uma transação** (o pool tem `auto-commit=false`: um `UPDATE` avulso do `JdbcTemplate` não era gravado, achado T1 da sessão).
- **Ator:** o vendedor logado é injetado no `SecurityContextHolder` de cada thread, com as roles em memória (sem gravar `role_usuario`).
- **T1 `testUltimaUnidadeSoVendeUmaVez`:** 2 pedidos, 1 peça. Exatamente um fatura.
- **T2 `testMesmoPedidoNaoBaixaEstoqueDuasVezes`:** o mesmo pedido em 2 threads. Estoque sai uma vez.
- **T3 `testSeisVendasParaTresUnidadesNaoPassamDoEstoque`:** 6 pedidos, 3 peças. Três fecham, estoque zero.
- **T4 `testBancoRecusaEstoqueNegativo`:** `UPDATE` direto com estoque -1 é recusado pelo banco.

Os testes T1 a T3 dependem dos locks (ver seção 1).

## 7. Divergências de dados (diagnóstico somente leitura, sem correção)

Nenhuma correção foi feita. Corrigir dado exige seu aval, plano e impacto (regra da missão).

| Caso | Evidência | Leitura |
|---|---|---|
| **Pedido 1 (PED-2026-0001)** | Diferença entre `sub_total` (1500,00) e a soma dos itens (270,00). | **Ignorado por decisão do responsável (2026-12-16).** Não corrigido, não excluído, sem nenhuma alteração no banco. Não entra mais como pendência. |
| **Pedidos 3223 a 3243 (21 pedidos)** | `total` ≠ soma dos itens, mas `total` = `sub_total` + frete − desconto em todos | **Não é divergência.** Era só o frete. Os itens somam `sub_total`. |
| **Pedidos 3223, 3224, 3225** | `sub_total` 0, sem itens, frete 10,50 | **Observação.** Pedido sem itens com total > 0. Verificar se são testes antigos ou pedidos de frete puro. |
| **Produto 4 (Notebook Dell Inspiron Super 3)** | estoque 20, zero movimentações | Estoque sem histórico de movimento: carga direta ou seed. Não há como provar a origem pelos dados. |
| **Produto 1 (Notebook Dell Inspiron)** | estoque 20, 3 movimentações | Não foi possível confirmar se 20 bate com o saldo das movimentações. Depende das regras de sinal de cada tipo (ENTRADA_INVENTARIO, CANCELAMENTO), que não revisei nesta rodada. |

**Próximo passo para estes casos:** consulta de conciliação item a item (saldo de movimentações por tipo e sinal) e decisão sua por caso. Nenhum `UPDATE` ou `DELETE` em massa foi executado.

## 8. Backup (revisão)

- O repositório **não tem** rotina de backup agendada nem configuração de WAL/`archive_mode`.
- A única instrução é `docs/Flyway.md`: fazer `pg_dump -Fc` antes de mexer em produção.
- **Não há teste de restauração** registrado.
- **Recomendação (não implementada, é operação de infraestrutura):**
  1. Backup lógico diário (`pg_dump -Fc`) e backup físico com PITR (WAL) para produção.
  2. Teste de restauração em banco separado, com a data do último backup.
  3. Antes de qualquer migração em produção: `pg_dump -Fc` com o nome da versão no arquivo.

## 9. Próximas ações (todas dependem de você)

1. Conciliação de estoque dos produtos 1 e 4 (seção 7). O pedido 1 foi ignorado por decisão do responsável.
2. Autorizar (ou não) a migração 100000 e a 110000 em produção, depois de medir o tamanho das tabelas.
3. Decidir sobre `@Version` (A3) e sobre `lock_timeout` (A5).
4. Investigar a causa da reversão de tipo observada (seção 4.3) e resolver P22.
5. Definir a política de backup e um teste de restauração (seção 8).

## 10. Limites desta rodada

- Não há teste de deadlock nem de carga.
- A concorrência testada é de 2 a 6 threads, no mesmo banco, com a ordem de travamento revisada por leitura.
- As constraints compostas foram validadas no dev, não em produção.
- O perfil `prod` deste projeto aponta para o banco de desenvolvimento: não foi usado nesta rodada.

## 11. Controle otimista (`@Version`)

**Migração `V20261216_120000__versao_otimista.sql`**
- **Problema:** sem versão, duas edições concorrentes do mesmo cadastro se sobrescrevem sem aviso (*last write wins*).
- **SQL:** `ALTER TABLE public.<tabela> ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;` nas 12 tabelas editáveis: `categoria`, `chamado`, `cliente_funcionario`, `empresa`, `item_pedido`, `mensagem`, `pedido`, `pessoa`, `plano`, `produto`, `role`, `usuario`.
- **Fora de propósito:** `movimentacao_produto`, históricos de status (append-only) e `role_usuario` (associação).
- **Impacto:** no PostgreSQL 11 e em versões posteriores, adicionar coluna com default constante é só mudança de metadados, sem reescrever a tabela. Verificado no dev: as 12 colunas estão `bigint NOT NULL DEFAULT 0`.
- **Risco:** baixo na estrutura. Atualizações sem `version` passam a ser recusadas com 400: quem chama a API precisa enviar a versão lida (ver "Contrato para o front-end").
- **Rollback:** `ALTER TABLE public.<tabela> DROP COLUMN version;` nas 12 tabelas, com a versão anterior da aplicação no ar. Só com autorização.
- **Implantação:** mesma regra das outras migrações (backup antes, teste em cópia primeiro).

**Como funciona**
- Entidades: `@Version private Long version;` nas 12 entidades acima. O JPA incrementa a versão a cada UPDATE que muda algum campo. Se nenhum campo mudou, não há UPDATE e a versão não sobe.
- Resposta: todo DTO de cadastro coberto traz `version`. A tela guarda o valor junto do registro e não exibe ao usuário.
- Atualização (`/atualizar`, `/atualizarComItens`): a requisição precisa devolver `version`, igual ao `id`.
  - sem `version`: **400**, mensagem `ControleVersao.MENSAGEM_SEM_VERSAO`;
  - `version` diferente da atual no banco: **409**, mensagem `ControleVersao.MENSAGEM` ("Este registro foi alterado por outra operação…");
  - `version` igual: grava e responde com a `version` nova.
- Criação (`salvar`): o `version` enviado é ignorado (o serviço zera antes de gravar).
- Colisão no mesmo instante: se duas transações gravam o mesmo registro, a segunda recebe `ObjectOptimisticLockingFailureException`, respondida como **409** pelo `GlobalExceptionHandler`.
- Pedido e produto continuam travados (`PESSIMISTIC_WRITE`). O lock é `entityManager.refresh(x, PESSIMISTIC_WRITE)`, e não mais `lock(x)` seguido de `refresh(x)`: com `@Version`, o `lock(x)` numa entidade lida antes de outra transação gravar falhava com `OptimisticLockException` cru (500).
- Fora do controle de versão: `movimentacao_produto` (imutável), históricos (append-only) e `role_usuario` (associação).

**Contrato para a tela (oculto para o usuário)**
1. Ao carregar um registro, guardar o campo `version` da resposta.
2. Ao salvar uma alteração, enviar esse `version` no corpo, junto do `id`.
3. Tratar a resposta da atualização:
   - **200**: substituir o registro local pelo devolvido (traz a `version` nova);
   - **409**: outra alteração foi salva antes. Recarregar o registro e reaplicar a edição ao usuário, sem mostrar o número da versão;
   - **400**: a tela não enviou `version`; é erro de implementação do front-end.

**Testes**
- `TestControleVersao` (unitário): sem versão dá 400; versão igual passa; versão antiga dá 409.
- `TestVersaoOtimistaBanco` (banco real): versão começa em 0, sobe a cada gravação, e uma gravação com versão antiga é recusada.
- `TestCategoriaController.testAtualizarComVersao` (API): sem `version` responde 400; versão antiga, 409; versão atual, 200 com `version` nova na resposta.
- Os demais testes de API e de serviço enviam a versão lida.
- `TestConcorrenciaEstoqueBanco` continua passando com o novo lock.
