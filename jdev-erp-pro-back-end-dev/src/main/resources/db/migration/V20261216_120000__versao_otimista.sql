-- [Flyway] Controle de concorrência otimista (@Version) nas entidades editáveis (auditoria de 2026-12-16).
-- Sem a coluna, um update concorrente sobrescreve o outro sem aviso (last write wins).
-- Default 0 preenche os registros existentes; o Hibernate passa a incrementar a versão a cada UPDATE.
-- Tabelas fora da lista: movimentacao_produto e históricos (append-only) e role_usuario (associação).
-- Idempotente: ADD COLUMN IF NOT EXISTS.
ALTER TABLE public.categoria ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.chamado ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.cliente_funcionario ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.empresa ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.item_pedido ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.mensagem ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.pedido ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.plano ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.produto ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.role ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
ALTER TABLE public.usuario ADD COLUMN IF NOT EXISTS version bigint NOT NULL DEFAULT 0;
