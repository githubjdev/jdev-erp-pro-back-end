# Pendências — decisões em aberto

Esta é a lista única de dúvidas do projeto. Os outros documentos citam cada item pelo número (P1 a P33).
Quando uma pendência for respondida, registre a decisão aqui, atualize os arquivos afetados e marque o item como resolvido.

O relatório da sessão de 2026-11-11 (DTOs, open-in-view, testes, JwtFilter, área admin e regras alinhadas ao banco) está em `docs/relatorios/relatorio-sessao-2026-11-11.pdf`.

## Em aberto: proposta conferida com os enums reais

### P17 — Estoque
A classificação proposta foi comparada com o `TipoMovimentacaoProduto`. A tabela abaixo usa os nomes que existem no código.

| Tipo (enum atual) | Efeito proposto |
|---|---|
| `ENTRADA_COMPRA`, `ENTRADA_DEVOLUCAO_CLIENTE`, `ENTRADA_TRANSFERENCIA`, `ENTRADA_PRODUCAO`, `ENTRADA_AJUSTE` | soma no estoque físico |
| `ENTRADA_BONIFICACAO` | soma (não estava na proposta) |
| `ENTRADA_INVENTARIO` / `SAIDA_INVENTARIO` | soma ou subtrai a diferença do inventário |
| `SAIDA_VENDA`, `SAIDA_DEVOLUCAO_FORNECEDOR`, `SAIDA_TRANSFERENCIA`, `SAIDA_CONSUMO_INTERNO`, `SAIDA_PERDA`, `SAIDA_AJUSTE` | subtrai do estoque físico |
| `SAIDA_AVARIA`, `SAIDA_FURTO`, `SAIDA_BONIFICACAO`, `SAIDA_BRINDE` | subtrai (não estavam na proposta) |
| `RESERVA_ESTOQUE` / `LIBERACAO_RESERVA` | não mexe no físico: soma ou tira da reserva |

**Diferenças entre a proposta e o código**
- `SAIDA_PRODUCAO` e `CANCELAMENTO` não existem no enum.
  - Criar exige atualizar o CHECK `movimentacao_produto_tipo_movimentacao_produto_check` por script.
  - Alternativa para o cancelamento: gerar o movimento inverso.
- Não há estoque reservado: o `Produto` só tem `estoque` e `estoqueMinimo`. É preciso uma coluna nova, como `estoque_reservado` (script V2), e definir se o disponível é `estoque − reservado`.

**Pedido de venda: os eventos da proposta no `StatusPedido` atual**

| Evento | Status atual | Efeito |
|---|---|---|
| criado | `AGUARDANDO_PAGAMENTO` | reserva |
| aprovado | `PAGAMENTO_APROVADO` | — |
| separado | `SEPARADO` | — |
| faturado ou expedido | `FATURADO` | baixa o físico e libera a reserva |
| cancelado | `CANCELADO` | libera a reserva |
| devolução recebida | `DEVOLVIDO` | soma no físico |

**Resolvido em 2026-12-10 (regra 113):**
- Reserva: `RESERVA_ESTOQUE` e `LIBERACAO_RESERVA` agora alteram `Produto.estoqueReservado` (migração `V20261210_120000`). Saída usa o disponível (físico menos reservado). Reserva não mexe no físico.
- Bonificação (`TipoPedido.BONIFICACAO`): saída `SAIDA_BONIFICACAO` no faturamento, e o cancelamento estorna com `ENTRADA_AJUSTE`.
- Bonificação, brinde, avaria, furto e inventário já tinham efeito pelo prefixo do tipo (`ENTRADA_` soma, `SAIDA_` subtrai). Não mudou.
- Movimentação de estoque é imutável (decisão do usuário, 2026-12-10): não se edita nem se exclui. A correção é um lançamento de sentido contrário. Código: `MovimentacaoProdutoService.atualizar()`, `deleteById()` e `deleteByIdAndPedido()` recusam.

**Resolvido em 2026-12-10 (regra 118):** `SAIDA_PRODUCAO` e `CANCELAMENTO` criados. O cancelamento estorna uma movimentação lançada, uma vez só, com efeito contrário.

**Ainda em aberto:**
- Outros tipos de pedido sem movimento de estoque: `ORCAMENTO`, `PEDIDO_PRODUCAO`, `PEDIDO_TRANSFERENCIA`, `DEVOLUCAO_CLIENTE`, `DEVOLUCAO_FORNECEDOR`, `CONSIGNACAO`, `REMESSA` e `RETORNO`. Orçamento reservar estoque automaticamente é uma decisão separada.
- Idempotência: o movimento automático de cada mudança de status deve ser gerado uma vez só. Proposta: guardar o vínculo pedido + tipo + item.

### P19 — Transições de status (resolvida em 2026-12-10)
Matriz de mercado, por tipo de pedido, em `StatusPedido.proximosPermitidos(TipoPedido)`. Decisões: retirada no balcão vai de `FATURADO` para `ENTREGUE`; cancelar até o envio devolve o estoque (P34); reembolso vale para `DEVOLVIDO` e para `CANCELADO` só se o pedido foi pago (`dataPagamento`); compra não passa por separação nem faturamento. Ver regra 112.

Para o `Chamado`, todos os status da proposta existem. O `StatusChamado` tem mais quatro: `EM_ANALISE`, `EM_DESENVOLVIMENTO`, `EM_TESTES` e `AGUARDANDO_HOMOLOGACAO`. Esta é a matriz com eles encaixados:

| Status atual | Próximos permitidos (proposta) |
|---|---|
| `ABERTO` (inicial) | `EM_ANALISE`, `EM_ATENDIMENTO`, `CANCELADO` |
| `EM_ANALISE` | `EM_ATENDIMENTO`, `EM_DESENVOLVIMENTO`, `AGUARDANDO_CLIENTE`, `CANCELADO` |
| `EM_ATENDIMENTO` | `AGUARDANDO_CLIENTE`, `EM_DESENVOLVIMENTO`, `RESOLVIDO`, `CANCELADO` |
| `AGUARDANDO_CLIENTE` | `EM_ATENDIMENTO`, `CANCELADO` |
| `EM_DESENVOLVIMENTO` | `EM_TESTES`, `CANCELADO` |
| `EM_TESTES` | `AGUARDANDO_HOMOLOGACAO`, `EM_DESENVOLVIMENTO` |
| `AGUARDANDO_HOMOLOGACAO` | `RESOLVIDO`, `EM_DESENVOLVIMENTO` |
| `RESOLVIDO` | `FECHADO`, `EM_ATENDIMENTO` (reabertura) |
| `FECHADO`, `CANCELADO` | nenhum (finais) |

**Respondido em 2026-12-10:**
- Status inicial do chamado: ABERTO, forçado na criação. O request não escolhe o status.
- Datas automáticas: o pedido já preenchia `dataPagamento` e `dataCancelamento`. O chamado `FECHADO` agora preenche `dataFechamento` e `fechadoUser` do usuário logado. O chamado não tem data de cancelamento.
- Histórico de status: tabelas `chamado_status_historico` e `pedido_status_historico` (migrações `V20261210_140000` e `V20261210_150000`).
- Motivo obrigatório no cancelamento (pedido e chamado) e na reabertura do chamado.
- Quem muda status do pedido: ADMIN, VENDEDOR e GERENTE. Já era assim.
- Orçamento sem pagamento: ainda não implementado, porque precisa de desenho de fluxo (ver abaixo).

**Ainda em aberto:**
- As duas matrizes acima.
- O status inicial é sempre o da tabela, ou o cadastro aceita outro?
- O pedido de compra e o orçamento seguem o mesmo fluxo de venda? O orçamento não tem pagamento.
- Datas automáticas (proposta):
  - `PAGAMENTO_APROVADO` preenche `dataPagamento`;
  - `CANCELADO` preenche `dataCancelamento`;
  - `FECHADO` preenche `fechadoUser` (o usuário logado) e `dataFechamento`.
- Histórico de status (anterior, novo, usuário, data, motivo):
  - Proposta: tabelas novas `pedido_status_historico` e `chamado_status_historico` (script V2).
  - O motivo é obrigatório no cancelamento e na reabertura?
- Quem pode mudar o status: qualquer usuário da empresa ou só alguns?

## Em aberto em 2026-12-09 (sem decisão)
Pendências do trabalho de 2026-12-09 (atendente, limites, dashboard, refresh token e WebSocket). Nenhuma foi decidida. Elas ficam aqui até você responder.

- **P26 — unicidade do título do chamado (resolvida em 2026-12-10):** decidido manter a unicidade por empresa. O atendente pode saber que um título já existe. Regra 99 sem mudança.
- **P27 — autor da mensagem (resolvida em 2026-12-10):** `Mensagem.autor` guarda quem escreveu (migração `V20261210_130000`). O autor é sempre o usuário logado, REST e WebSocket. Mensagens anteriores ficam sem autor, porque o banco não registra quem escreveu. Regra 105.
- **P28 — reuso de refresh token (resolvida em 2026-12-10):** refresh válido que não é o da sessão zera `token_sessao` e `refresh_token`. A sessão inteira cai, e quem tiver o par, o atacante ou o próprio usuário em outro aparelho, precisa logar de novo. Um refresh inválido ou vencido não zera a sessão. Regra 6a. Código: `UsuarioService.renovarToken()`.
- **P29 — origens do WebSocket (adiada, aguarda domínio e deploy):** o endpoint aceita qualquer origem (`allowedOriginPatterns("*")`), pelo mesmo critério do CORS atual. Quais origens liberar em dev e em prod? Afeta `ConfiguracaoWebSocket`.
- **P30 — escala do WebSocket:** o broker é simples e em memória (`/topic`), então serve a uma instância só. Com mais de uma instância, é preciso um broker externo (ex.: RabbitMQ ou Redis). Afeta `ConfiguracaoWebSocket`.
- **P31 — autorização do `ChatController` (resolvida em 2026-12-10):** decidido exigir autenticação para enviar mensagem. A conexão WebSocket só é aceita com token de acesso válido (interceptor), e o `ChatService` confere se o usuário é o atendente ou o cliente do chamado, em cada assinatura e envio. Exceção à P9: o `ChatController` não tem @PreAuthorize, porque a checagem por chamado é mais precisa que uma role. Afeta `ChatController` e a P9.
- **P32 — validade dos tokens (resolvida em 2026-12-10):** acesso 15 min e renovação 8 h. Os valores ficam em `application.properties`: `jwt.access-expiration=${JWT_ACCESS_EXPIRATION:900000}` e `jwt.refresh-expiration=${JWT_REFRESH_EXPIRATION:28800000}`. Mudam só pela variável de ambiente, sem mexer nos perfis. A renovação de 8 h faz o refresh vencer no fim da jornada. A chave antiga `jwt.expiration` ainda está em `application-dev.properties` e `application-prod.properties`, mas não tem efeito. Remover quando esses arquivos forem editados (contêm segredo).
- **P33 — premissas do dashboard e do histórico (resolvida em 2026-12-10):** venda é pedido de tipo `VENDA` com status a partir de pagamento aprovado. Compra, brinde e bonificação ficam fora do painel, do histórico e dos clientes ativos (regra 115). Cliente ativo é o que comprou no período. O limite do plano conta só o que está ativo: bloqueado não ocupa vaga (regra 100). Chamado aberto é o que está fora de RESOLVIDO, FECHADO e CANCELADO. Reativar cliente/funcionário ou liberar usuário também confere o limite do plano (regra 116).

**Integração e tarefas (não são decisões):**
- **Front:** ao receber 401 por token expirado, chamar `/api/usuario/refresh` e reconectar o WebSocket com o token novo. Não verificado, porque o front não está neste repositório.
- **`-pro` não sincronizado (P2):** falta levar para o `-pro` o refresh token, o WebSocket, o perfil atendente (`V20261209_100000`), os limites do plano, o dashboard, o histórico, o estoque baixo e as migrações `V20261125_*`. Só fazer quando você pedir, conforme o `CLAUDE.md`.
- **Teste de protocolo do WebSocket:** falta um teste com cliente STOMP real (`RANDOM_PORT`), conferindo que CONNECT sem token é recusado. Os 10 testes de `TestAutenticacaoWebSocket` e os 9 de `TestChatService` cobrem só a lógica, não o transporte.

## Resolvidas
- **P35 — recebimento parcial (2026-12-10):** a compra pode ser recebida em partes, por item. Cada entrega entra no estoque na hora (`ENTRADA_COMPRA`) e fica em `ItemPedido.quantidadeRecebida` (migração `V20261210_110000`). O pedido continua `PAGAMENTO_APROVADO` até tudo chegar, e aí vai sozinho para `RECEBIDO`. Compra com parte recebida não pode ser cancelada (regra 111). Código: `PedidoService.receberItens()`, `EstoquePedidoService.receber()`.
- **P35 (2026-12-10):** compra recebida pode ser devolvida ao fornecedor (`RECEBIDO` → `DEVOLVIDO`). O estoque sai de volta pelo estorno que já existia (`SAIDA_DEVOLUCAO_FORNECEDOR`). Compra devolvida é final. Código: `StatusPedido.proximosPermitidos()`, `PedidoService.alterarStatus()`.
- **P34 (2026-12-10):** cancelar depois de faturado e antes do envio (`FATURADO` e `AGUARDANDO_ENVIO`) devolve o estoque, sem nota fiscal. Depois de `ENVIADO`, vale só a devolução. Afeta `StatusPedido.proximosPermitidos()`. A parte fiscal fica para depois, porque o sistema ainda não emite nem cancela nota.
- **P14 (2026-12-10):** o usuário é opcional também na edição de `ClienteFuncionario`. Implementado em `ClienteFuncionarioService.atualizar()`.
- **P16 (2026-12-10):** vigência vazia é sem vencimento. O acesso vale até o dia do vencimento. O `ROLE_ADMIN` não é bloqueado. `totalUsuario` e `totalCliente` são calculados pelo back-end. Implementado: `Empresa.planoVigente()`, `Usuario.bloqueadoPorPlano()` no login e no `UsuarioDetailsService`, e totais contados ao ler em `EmpresaService` (regras 106 e 107).
- **P17 (2026-12-10):** baixa de estoque pela regra de mercado. Venda e brinde dão baixa no faturamento (`FATURADO`). Compra dá entrada no recebimento, com o status novo `RECEBIDO` (migração `V20261210_100000`). Pagamento aprovado não mexe no estoque. Movimentação manual altera o estoque na hora, e a venda da última unidade não é recusada. Código: `EstoquePedidoService.momentoDaBaixa()` e `PedidoService.alterarStatus()`. Cancelar depois de faturado e antes do envio devolve o estoque (P34).
- **P18 (2026-12-10):** o desconto é em R$. O preço unitário usa o campo `precoUnitario` que já existe, sem coluna nova. As fórmulas da proposta estão em `PedidoCalculoService`, e as respostas não as contestaram.
- **Papel dos projetos (2026-12-10), resolve P2:** o `-pro` é o projeto de produção. O trabalho continua no `-dev`, e o `-pro` recebe as mudanças por cópia, mantendo só os nomes próprios (banco, context-path, log e nome do projeto).
- **P3, P22, P23 e P24 (2026-12-10):** descartadas pelo usuário. Não há ação.
- **P1, P5, P6 e P8 (2026-12-10):** descartadas pelo usuário, fora do escopo do projeto. Não há ação.
- **Decisões de 2026-12-09 (implementadas no `-dev`, sem commit):**
  - **P19 — matriz do `Chamado`:** confirmada e implementada em `StatusChamado.proximosPermitidos()`. A matriz do `Pedido` está resolvida (P19, 2026-12-10).
  - **Limites do plano (P16):** cadastro de usuário e de cliente recusado acima do limite. Implementado. Plano ativo e vigência continuam em aberto.
  - **Venda realizada:** pagamento aprovado em diante. Vale para histórico do cliente e dashboard. Implementado.
  - **Chamados abertos (dashboard):** qualquer status fora de RESOLVIDO, FECHADO e CANCELADO. Dado do estado atual, não do período.
  - **Estoque baixo:** campo `estoqueBaixo` no produto, mais a consulta `estoqueBaixo`. Implementado.
  - **Login:** continua pelo `login` do usuário. A decisão anterior "só e-mail" foi revertida; nada a implementar.
  - **Pagamento simulado:** usa o enum de pagamento que já existe. Nada a implementar.
  - **Atendente (1.4 a 1.6, parte do atendente):** `ROLE_ATENDENTE` pela migração `V20261209_100000`. Atendente só vê, altera e abre os próprios chamados, não exclui e não passa chamado para outro. Implementado, com teste de API.
  - **Refresh token (1.3):** implementado. Acesso curto (15 min) e refresh (7 dias na entrega; hoje 8 h, ver P32), com rotação e sessão única pelo `token_sessao`. Ver regras 6 e 6a. O `jwt.expiration` saiu do código: a validade vem de `jwt.access-expiration` e `jwt.refresh-expiration` (com padrão no código). O `application-prod.properties` ainda tem `jwt.expiration`, sem efeito, até o `-pro` ser sincronizado.
  - **WebSocket para o chat (5.9): feito**, em STOMP sobre `/ws` (regras 103 a 105). Broker simples em memória (`/topic`), origens `*` (mesmo critério do CORS) e `ChatController` sem `@PreAuthorize`: a autorização fica no interceptor e no `ChatService`. Depois que o token de acesso vence (15 min), SUBSCRIBE e SEND são recusados: o front renova com `/api/usuario/refresh` e reconecta com o token novo.
- **Token gravado no usuário:** confirmado. `existsByTokenParaUser` confere `usuario.token_sessao`.
- **`mvn package` / `spring-boot:run` (2026-11-12):** falhavam com "Unable to find main class" por causa da main de instância (`void main`).
  - A main passou a `public static void main`, porque o `JarLauncher` do Spring Boot 4.0.6 também só chama main estática.
  - O JAR é gerado e roda com `java -jar`.
- **P25 — Proteção do administrador e `deletar-todos` de usuários (2026-11-12):** decidido e implementado.
  - Usuário com `ROLE_ADMIN` nunca é apagado pela API, por ninguém. Para apagar, outro admin remove antes a `ROLE_ADMIN` dele.
  - O admin logado não remove o próprio acesso: não se apaga, não se bloqueia (`liberado=false`), não remove nem altera as próprias associações em `RoleUsuario` e não renomeia nem apaga uma role que ele tem (ex.: `ROLE_ADMIN`). As recusas dizem o que fazer.
  - `deletar-todos` apaga só os usuários que não são admin e solta antes o vínculo com `cliente_funcionario` (a falha por FK acabou).
  - Complemento (2026-11-12):
    - um admin não bloqueia outro (`liberado=false` ou nulo);
    - o admin logado não apaga nem bloqueia a própria empresa;
    - `ROLE_USER` e `ROLE_ADMIN` não podem ser renomeadas nem apagadas, por ninguém;
    - `liberado` nulo vira `false` no cadastro e na edição de usuário, e `Usuario.isEnabled()` trata nulo como bloqueado;
    - `bloqueio` nulo vira `false` no cadastro e na edição de empresa.
  - Mantido de propósito: bloquear outra empresa, mesmo com admins, continua permitido (é como se corta um cliente do SaaS).
  - Regras 17a, 27b, 31a a 31g e 44a de `docs/regras-negocio.md`. Testes: `TestUsuarioService`, `TestRoleService`, `TestRoleUsuarioService`, `TestEmpresaService`, `TestUsuario`, `TestUsuarioController`, `TestRoleController`, `TestRoleUsuarioController`, `TestEmpresaController`.
- **P4 — execução do `V1_INIT.sql` (2026-11-12):** resolvida pela adoção do Flyway.
  - O script virou a migração `V20261112_161000__carga_inicial.sql` e roda sozinho, só em banco novo.
  - Uma trava recusa a execução se `plano`, `empresa` ou `pessoa` tiverem dados.
  - Banco existente recebe baseline e não a executa (`docs/Flyway.md`).
- **PostgreSQL local:** é o serviço `postgresql-x64-18`, na porta 5433.
- **Testes:** os 9 passam com o JDK 25 e `-Dmaven.compiler.proc=full`.
- **Extensão `unaccent`:** está ativa no banco dev. O `pg_trgm` ainda não é usado.
- **P7 — erro do `JwtFilter` (2026-11-11):** decidido responder conforme o erro.
  - Token recusado responde 401 pelo `JwtAuthenticationEntryPoint`, com o motivo na mensagem: inválido, expirado, sessão substituída, usuário ou empresa bloqueados.
  - Erro inesperado responde 500 pelo `GlobalExceptionHandler`.
  - O login continua aberto com um token recusado no header. Antes da correção, esse caso falhava.
  - O `JwtService.validarToken` saiu: a validação fica no `extrairLogin`.
  - Testes: `TestJwtFilter` e `TestJwtFilterUnitario`.
- **P9 — `@PreAuthorize` (2026-11-11):** decidido usar nos dois lugares, `@PreAuthorize` no controller e `isAdmin()` no service.
  - Todo controller tem `@PreAuthorize`: `isAuthenticated()` para dados da empresa e `hasAuthority('ROLE_ADMIN')` para a área de administração.
  - O `isAdmin()` continua no service.
  - A negação do `@PreAuthorize` responde 403 pelo `GlobalExceptionHandler`. Antes, cairia no handler genérico como 500.
- **P10 — área de administração só para `ROLE_ADMIN` (2026-11-11):**
  - Só o admin acessa `Plano`, `Role`, `RoleUsuario`, `Empresa` (o usuário comum vê só a própria empresa) e o cadastro, a edição e a exclusão de usuários.
  - Corrigidos também:
    - o usuário comum só troca a própria senha;
    - a injeção de JPQL pelo `sort` da paginação, que permitia ler o token de sessão do admin;
    - a ordem das verificações em `EmpresaService.salvar()`.
  - Testes: `security/TestPermissoesAdmin` (os endpoints da área admin com um usuário comum) e os `Test*Service`.
- **P11 — Plano FREE (2026-11-11):** o FREE é inserido direto no banco e não se cadastra outro pela API.
  - `PlanoService.salvar()` recusa FREE quando já existe um.
  - `atualizar()` recusa transformar outro plano em FREE.
  - O valor segue o CHECK `plano_valor_mensal_check`: FREE com 0 (só o próprio FREE pode ser editado com 0); os demais, de R$ 49 a R$ 200.
  - Testes: `TestPlanoService` e `TestPlanoController`.
- **P12 — Unicidade de CPF, CNPJ, e-mail e inscrição estadual (2026-11-11):** únicos no banco inteiro, como já é hoje; vale também para `ClienteFuncionario.unique_pessoa`. Nada a mudar.
- **P13 — CPF e CNPJ (2026-11-11, revisada no mesmo dia):** e-mail obrigatório para qualquer pessoa; CPF obrigatório só para pessoa física; CNPJ obrigatório só para pessoa jurídica. Os três continuam únicos no banco inteiro (P12).
  - Substitui a primeira decisão do dia (CPF, CNPJ e e-mail obrigatórios para todos).
  - Banco: `V2_PESSOA_DOCUMENTO_POR_TIPO.sql` tira o `NOT NULL` de `cpf` e `cnpj` e cria `pessoa_cpf_pessoa_fisica_check`, `pessoa_cnpj_pessoa_juridica_check` e `pessoa_email_preenchido_check`. O script não altera dados e para sem mudar nada se algum cadastro estiver fora da regra.
  - **Aplicado em:** dev em 2026-11-11 (sem erro; os 3 cadastros já cumpriam a regra). Prod pendente: o `-pro` já tem o código novo (2026-11-12), então o V2 precisa ir para o banco `jdev-erp-pro-prod` antes de subir o `-pro`. Sem ele, cadastrar pessoa física sem CNPJ ou jurídica sem CPF esbarra no `NOT NULL` do banco.
  - **Desde 2026-11-12** é a migração Flyway `V20261112_162000__pessoa_documento_por_tipo.sql`. Se o `-pro` adotar o Flyway (P23), o prod recebe baseline em `20261112.161000` e o Flyway aplica o V2 sozinho.
  - Back-end: `Pessoa.isCpfInformadoParaPessoaFisica()` e `isCnpjInformadoParaPessoaJuridica()` (`@AssertTrue`); `setCpf`/`setCnpj` gravam em branco como `NULL`, para não bater na unique. `@NotNull` em `ativo` continua.
  - Testes: `model/TestPessoa` e `TestPessoaController`.
- **P15 — Preço e estoque (2026-11-11):** decidido seguir os CHECK do banco: preço, estoque e estoque mínimo obrigatórios e no mínimo 1.
  - No `Produto`, entrou `@NotNull` nos três, e as mensagens agora dizem "no mínimo" (antes diziam "maior que 1").
  - Sem script.
  - Ver o efeito no estoque em P17.
- **P20 — Datas e anexos (2026-11-11):** decidido seguir as restrições do banco.
  - `Pessoa.dataCadastro`: o `PessoaService` preenche com a data de hoje no cadastro e mantém a data na edição; a data do request é ignorada.
  - `Mensagem.arquivo` continua obrigatório (`NOT NULL`), agora com `@NotBlank` e mensagem.
  - Testes: `TestPessoaService`, `TestPessoaController` e `TestMensagemController`.
- **P21 — Exclusão em lote (2026-11-11):** só `ROLE_ADMIN`.
  - Vale para `deletarTodos` e `deletarTodosPorIds` de `ClienteFuncionario`, `ItemPedido`, `Mensagem`, `MovimentacaoProduto`, `Pedido`, `Pessoa` e `Produto`.
  - A checagem fica no controller (`@PreAuthorize`) e no service (403 "Apenas administradores podem excluir registros em lote.").
  - Os `deletarPorPedido`, `deletarPorChamado` e `deletarTodosPorChamado` continuam abertos: apagam só os filhos de um registro.
  - **Multiempresa:** mesmo para o admin, a exclusão em lote só alcança a empresa logada (o `empresaId` vem do token, nunca do request). Reforçado no `JpaJdevRepositoryImpl`:
    - a empresa da entidade é detectada pelo metamodelo do JPA (antes, `getDeclaredField`, que não via campo herdado e desligaria o filtro em silêncio);
    - `deleteAll(empresaId)` e `deletarAllById(ids, empresaId)` recusam entidade global (`Plano`, `Role`, `Empresa`, `RoleUsuario`) e empresa nula;
    - os métodos do Spring Data que apagavam sem filtro (`deleteAllByIdInBatch`, `deleteAllInBatch(lista)`, `deleteAllById`, `deleteAll(lista)`) e os `getOne`/`getById` passaram a ser bloqueados em entidade com empresa.
  - Nenhuma FK do banco tem `ON DELETE CASCADE` (conferido em 2026-11-11), então apagar na empresa logada não arrasta registro de outra; se outra empresa referenciar o registro, o banco recusa e nada é apagado.
  - Testes: `TestPermissoesAdmin`, os `Test*Service`, `repository/TestJpaJdevRepositoryImpl` e `security/TestIsolamentoExclusaoEmLote` (o admin de uma empresa tenta apagar em lote os registros de outra, sozinhos e misturados com os seus, e roda todos os `deletarTodos`; os registros das outras empresas não mudam).
