-- [Flyway] Perfil Atendente: atende chamados, mas só os que estão atribuídos a ele (regra no ChamadoService).
-- Idempotente: só cria a role se ainda não existir.

INSERT INTO public.role (id, acesso)
SELECT (SELECT COALESCE(MAX(id), 0) + 1 FROM public.role), 'ROLE_ATENDENTE'
 WHERE NOT EXISTS (SELECT 1 FROM public.role WHERE acesso = 'ROLE_ATENDENTE');

SELECT setval('public.seq_role', (SELECT GREATEST(COALESCE(MAX(id), 1), 1) FROM public.role));
