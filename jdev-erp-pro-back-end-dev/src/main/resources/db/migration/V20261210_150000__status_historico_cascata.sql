-- [Flyway] O histórico de status acompanha o registro: apagar o chamado ou o pedido apaga o histórico dele.
-- Sem isso, a exclusão do chamado ou do pedido falha por FK (o histórico é do próprio registro, não um dado independente).
-- Idempotente: troca as FKs de chamado e pedido por ON DELETE CASCADE.

ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_chamado_fk;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_chamado_fk FOREIGN KEY (chamado_id) REFERENCES public.chamado(id) ON DELETE CASCADE;

ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_pedido_fk;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_pedido_fk FOREIGN KEY (pedido_id) REFERENCES public.pedido(id) ON DELETE CASCADE;
