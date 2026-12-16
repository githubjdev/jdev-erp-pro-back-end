-- [Flyway] Integridade multiempresa no banco (auditoria de 2026-12-16).
-- A FK simples garante que a referência existe, mas não que ela seja da mesma empresa.
-- Com chave composta (coluna, empresa_id) -> tabela(id, empresa_id), o banco recusa vincular
-- um registro a outra empresa, mesmo se a aplicação falhar em checar.
-- Pré-condição verificada no dev: nenhum par cruza empresa (23 pares, todos com 0 divergências).
-- Idempotente: cada constraint é removida (se existir) e recriada.

-- 1) Chave única (id, empresa_id) nas tabelas referenciadas por outras
ALTER TABLE public.usuario DROP CONSTRAINT IF EXISTS usuario_id_empresa_key;
ALTER TABLE public.usuario ADD CONSTRAINT usuario_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.pessoa DROP CONSTRAINT IF EXISTS pessoa_id_empresa_key;
ALTER TABLE public.pessoa ADD CONSTRAINT pessoa_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.pedido DROP CONSTRAINT IF EXISTS pedido_id_empresa_key;
ALTER TABLE public.pedido ADD CONSTRAINT pedido_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.produto DROP CONSTRAINT IF EXISTS produto_id_empresa_key;
ALTER TABLE public.produto ADD CONSTRAINT produto_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.categoria DROP CONSTRAINT IF EXISTS categoria_id_empresa_key;
ALTER TABLE public.categoria ADD CONSTRAINT categoria_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.chamado DROP CONSTRAINT IF EXISTS chamado_id_empresa_key;
ALTER TABLE public.chamado ADD CONSTRAINT chamado_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.cliente_funcionario DROP CONSTRAINT IF EXISTS cliente_funcionario_id_empresa_key;
ALTER TABLE public.cliente_funcionario ADD CONSTRAINT cliente_funcionario_id_empresa_key UNIQUE (id, empresa_id);

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_id_empresa_key;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_id_empresa_key UNIQUE (id, empresa_id);

-- 2) Chaves compostas: a referência precisa ser da mesma empresa do registro que a contém.
-- Se alguma coluna for NULL, a FK não é checada (MATCH SIMPLE), como nas FKs simples.
ALTER TABLE public.chamado DROP CONSTRAINT IF EXISTS chamado_aberto_user_empresa_fkey;
ALTER TABLE public.chamado ADD CONSTRAINT chamado_aberto_user_empresa_fkey FOREIGN KEY (aberto_user_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.chamado DROP CONSTRAINT IF EXISTS chamado_atendente_empresa_fkey;
ALTER TABLE public.chamado ADD CONSTRAINT chamado_atendente_empresa_fkey FOREIGN KEY (atendente_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.chamado DROP CONSTRAINT IF EXISTS chamado_cliente_empresa_fkey;
ALTER TABLE public.chamado ADD CONSTRAINT chamado_cliente_empresa_fkey FOREIGN KEY (cliente_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.chamado DROP CONSTRAINT IF EXISTS chamado_fechado_user_empresa_fkey;
ALTER TABLE public.chamado ADD CONSTRAINT chamado_fechado_user_empresa_fkey FOREIGN KEY (fechado_user_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.cliente_funcionario DROP CONSTRAINT IF EXISTS cliente_funcionario_pessoa_empresa_fkey;
ALTER TABLE public.cliente_funcionario ADD CONSTRAINT cliente_funcionario_pessoa_empresa_fkey FOREIGN KEY (pessoa_id, empresa_id) REFERENCES public.pessoa(id, empresa_id);

ALTER TABLE public.cliente_funcionario DROP CONSTRAINT IF EXISTS cliente_funcionario_usuario_empresa_fkey;
ALTER TABLE public.cliente_funcionario ADD CONSTRAINT cliente_funcionario_usuario_empresa_fkey FOREIGN KEY (usuario_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.item_pedido DROP CONSTRAINT IF EXISTS item_pedido_pedido_empresa_fkey;
ALTER TABLE public.item_pedido ADD CONSTRAINT item_pedido_pedido_empresa_fkey FOREIGN KEY (pedido_id, empresa_id) REFERENCES public.pedido(id, empresa_id);

ALTER TABLE public.item_pedido DROP CONSTRAINT IF EXISTS item_pedido_produto_empresa_fkey;
ALTER TABLE public.item_pedido ADD CONSTRAINT item_pedido_produto_empresa_fkey FOREIGN KEY (produto_id, empresa_id) REFERENCES public.produto(id, empresa_id);

ALTER TABLE public.mensagem DROP CONSTRAINT IF EXISTS mensagem_atendente_empresa_fkey;
ALTER TABLE public.mensagem ADD CONSTRAINT mensagem_atendente_empresa_fkey FOREIGN KEY (atendente_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.mensagem DROP CONSTRAINT IF EXISTS mensagem_autor_empresa_fkey;
ALTER TABLE public.mensagem ADD CONSTRAINT mensagem_autor_empresa_fkey FOREIGN KEY (autor_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.mensagem DROP CONSTRAINT IF EXISTS mensagem_cliente_empresa_fkey;
ALTER TABLE public.mensagem ADD CONSTRAINT mensagem_cliente_empresa_fkey FOREIGN KEY (cliente_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.mensagem DROP CONSTRAINT IF EXISTS mensagem_chamado_empresa_fkey;
ALTER TABLE public.mensagem ADD CONSTRAINT mensagem_chamado_empresa_fkey FOREIGN KEY (chamado_id, empresa_id) REFERENCES public.chamado(id, empresa_id);

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_cancelada_empresa_fkey;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_cancelada_empresa_fkey FOREIGN KEY (movimentacao_cancelada_id, empresa_id) REFERENCES public.movimentacao_produto(id, empresa_id);

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_pedido_empresa_fkey;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_pedido_empresa_fkey FOREIGN KEY (pedido_id, empresa_id) REFERENCES public.pedido(id, empresa_id);

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_produto_empresa_fkey;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_produto_empresa_fkey FOREIGN KEY (produto_id, empresa_id) REFERENCES public.produto(id, empresa_id);

ALTER TABLE public.pedido DROP CONSTRAINT IF EXISTS pedido_cliente_empresa_fkey;
ALTER TABLE public.pedido ADD CONSTRAINT pedido_cliente_empresa_fkey FOREIGN KEY (cliente_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.pedido DROP CONSTRAINT IF EXISTS pedido_vendedor_empresa_fkey;
ALTER TABLE public.pedido ADD CONSTRAINT pedido_vendedor_empresa_fkey FOREIGN KEY (vendedor_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.produto DROP CONSTRAINT IF EXISTS produto_categoria_empresa_fkey;
ALTER TABLE public.produto ADD CONSTRAINT produto_categoria_empresa_fkey FOREIGN KEY (categoria_id, empresa_id) REFERENCES public.categoria(id, empresa_id);

ALTER TABLE public.usuario DROP CONSTRAINT IF EXISTS usuario_cliente_funcionario_empresa_fkey;
ALTER TABLE public.usuario ADD CONSTRAINT usuario_cliente_funcionario_empresa_fkey FOREIGN KEY (cliente_funcionario_id, empresa_id) REFERENCES public.cliente_funcionario(id, empresa_id);

-- Histórico: mantém o ON DELETE CASCADE da FK simples, senão apagar pedido/chamado seria bloqueado
ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_chamado_empresa_fkey;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_chamado_empresa_fkey FOREIGN KEY (chamado_id, empresa_id) REFERENCES public.chamado(id, empresa_id) ON DELETE CASCADE;

ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_usuario_empresa_fkey;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_usuario_empresa_fkey FOREIGN KEY (usuario_id, empresa_id) REFERENCES public.usuario(id, empresa_id);

ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_pedido_empresa_fkey;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_pedido_empresa_fkey FOREIGN KEY (pedido_id, empresa_id) REFERENCES public.pedido(id, empresa_id) ON DELETE CASCADE;

ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_usuario_empresa_fkey;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_usuario_empresa_fkey FOREIGN KEY (usuario_id, empresa_id) REFERENCES public.usuario(id, empresa_id);
