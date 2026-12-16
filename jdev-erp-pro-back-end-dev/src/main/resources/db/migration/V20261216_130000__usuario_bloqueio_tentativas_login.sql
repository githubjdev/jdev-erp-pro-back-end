-- [Segurança] Bloqueio temporário da conta após 5 senhas erradas (auditoria de autenticação, 2026-12-16).
-- tentativas_login_falhas: contador de senhas erradas desde o último login certo (ou desde o último bloqueio).
-- bloqueado_ate_login: até quando a conta fica bloqueada para login; nulo = sem bloqueio.
-- Aditiva: default 0 preenche as linhas existentes; nenhuma linha é alterada além disso.
-- Idempotente: ADD COLUMN IF NOT EXISTS.
SET lock_timeout = '5s';
ALTER TABLE public.usuario ADD COLUMN IF NOT EXISTS tentativas_login_falhas integer NOT NULL DEFAULT 0;
ALTER TABLE public.usuario ADD COLUMN IF NOT EXISTS bloqueado_ate_login timestamp without time zone NULL;
