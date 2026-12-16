-- [Flyway] Produto: estoque reservado (reserva sem baixa física, regra 113, decidida em 2026-12-10).
-- Idempotente: só cria o que ainda não existe (o ddl-auto=update do dev pode ter criado a coluna antes).
ALTER TABLE public.produto ADD COLUMN IF NOT EXISTS estoque_reservado double precision NOT NULL DEFAULT 0;

ALTER TABLE public.produto DROP CONSTRAINT IF EXISTS produto_estoque_reservado_check;
ALTER TABLE public.produto ADD CONSTRAINT produto_estoque_reservado_check CHECK (estoque_reservado >= 0 AND estoque_reservado <= estoque);
