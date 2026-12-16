-- [Flyway] Mensagem do chat: quem escreveu (P27, regra 105, decidida em 2026-12-10).
-- Idempotente: só cria o que ainda não existe (o ddl-auto=update do dev pode ter criado a coluna antes).
-- Mensagens anteriores ficam com autor_id NULL: o banco não registra quem escreveu. Mensagens novas sempre têm autor.
ALTER TABLE public.mensagem ADD COLUMN IF NOT EXISTS autor_id bigint;

ALTER TABLE public.mensagem DROP CONSTRAINT IF EXISTS autor_fk;
ALTER TABLE public.mensagem ADD CONSTRAINT autor_fk FOREIGN KEY (autor_id) REFERENCES public.usuario(id);
