-- [Flyway] Histórico de status do chamado e do pedido, com motivo (P19, decidido em 2026-12-10).
-- Cancelamento (pedido e chamado) e reabertura de chamado (RESOLVIDO -> EM_ATENDIMENTO) exigem motivo.
-- Idempotente: só cria o que ainda não existe (o ddl-auto=update do dev pode ter criado antes).

CREATE SEQUENCE IF NOT EXISTS public.seq_chamado_status_historico START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
CREATE SEQUENCE IF NOT EXISTS public.seq_pedido_status_historico START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;

CREATE TABLE IF NOT EXISTS public.chamado_status_historico (
    id bigint NOT NULL,
    chamado_id bigint NOT NULL,
    status_anterior character varying(40),
    status_novo character varying(40) NOT NULL,
    usuario_id bigint NOT NULL,
    data_hora timestamp without time zone NOT NULL,
    motivo text,
    empresa_id bigint NOT NULL,
    CONSTRAINT chamado_status_historico_pkey PRIMARY KEY (id),
    CONSTRAINT chamado_status_historico_motivo_check CHECK (
        (status_novo <> 'CANCELADO' AND NOT (status_anterior = 'RESOLVIDO' AND status_novo = 'EM_ATENDIMENTO'))
        OR (motivo IS NOT NULL AND btrim(motivo) <> '')
    )
);

ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_chamado_fk;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_chamado_fk FOREIGN KEY (chamado_id) REFERENCES public.chamado(id);
ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_usuario_fk;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_usuario_fk FOREIGN KEY (usuario_id) REFERENCES public.usuario(id);
ALTER TABLE public.chamado_status_historico DROP CONSTRAINT IF EXISTS chamado_status_historico_empresa_fk;
ALTER TABLE public.chamado_status_historico ADD CONSTRAINT chamado_status_historico_empresa_fk FOREIGN KEY (empresa_id) REFERENCES public.empresa(id);

CREATE TABLE IF NOT EXISTS public.pedido_status_historico (
    id bigint NOT NULL,
    pedido_id bigint NOT NULL,
    status_anterior character varying(40),
    status_novo character varying(40) NOT NULL,
    usuario_id bigint NOT NULL,
    data_hora timestamp without time zone NOT NULL,
    motivo text,
    empresa_id bigint NOT NULL,
    CONSTRAINT pedido_status_historico_pkey PRIMARY KEY (id),
    CONSTRAINT pedido_status_historico_motivo_check CHECK (
        status_novo <> 'CANCELADO' OR (motivo IS NOT NULL AND btrim(motivo) <> '')
    )
);

ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_pedido_fk;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_pedido_fk FOREIGN KEY (pedido_id) REFERENCES public.pedido(id);
ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_usuario_fk;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_usuario_fk FOREIGN KEY (usuario_id) REFERENCES public.usuario(id);
ALTER TABLE public.pedido_status_historico DROP CONSTRAINT IF EXISTS pedido_status_historico_empresa_fk;
ALTER TABLE public.pedido_status_historico ADD CONSTRAINT pedido_status_historico_empresa_fk FOREIGN KEY (empresa_id) REFERENCES public.empresa(id);
