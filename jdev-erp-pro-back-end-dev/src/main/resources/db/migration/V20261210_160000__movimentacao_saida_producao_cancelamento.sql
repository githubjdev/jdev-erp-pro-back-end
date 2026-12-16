-- [Flyway] Movimentação de estoque: SAIDA_PRODUCAO (consumo na produção) e CANCELAMENTO (estorno de uma movimentação lançada). Decidido em 2026-12-10, regra 118.
-- Idempotente: só cria o que ainda não existe.

-- Cancelamento aponta para a movimentação cancelada. Só o cancelamento tem essa referência.
ALTER TABLE public.movimentacao_produto ADD COLUMN IF NOT EXISTS movimentacao_cancelada_id bigint;

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_cancelada_fk;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_cancelada_fk FOREIGN KEY (movimentacao_cancelada_id) REFERENCES public.movimentacao_produto(id);

-- Cada movimentação só é cancelada uma vez
CREATE UNIQUE INDEX IF NOT EXISTS movimentacao_produto_cancelada_unica ON public.movimentacao_produto (movimentacao_cancelada_id) WHERE movimentacao_cancelada_id IS NOT NULL;

ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_cancelamento_referencia_check;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_cancelamento_referencia_check CHECK (
    (tipo_movimentacao_produto = 'CANCELAMENTO' AND movimentacao_cancelada_id IS NOT NULL)
    OR (tipo_movimentacao_produto <> 'CANCELAMENTO' AND movimentacao_cancelada_id IS NULL)
);

-- Lista de tipos: a da estrutura inicial mais SAIDA_PRODUCAO e CANCELAMENTO
ALTER TABLE public.movimentacao_produto DROP CONSTRAINT IF EXISTS movimentacao_produto_tipo_movimentacao_produto_check;
ALTER TABLE public.movimentacao_produto ADD CONSTRAINT movimentacao_produto_tipo_movimentacao_produto_check CHECK (tipo_movimentacao_produto IN (
    'ENTRADA_COMPRA', 'ENTRADA_DEVOLUCAO_CLIENTE', 'ENTRADA_TRANSFERENCIA', 'ENTRADA_PRODUCAO', 'ENTRADA_AJUSTE', 'ENTRADA_BONIFICACAO', 'ENTRADA_INVENTARIO',
    'SAIDA_VENDA', 'SAIDA_DEVOLUCAO_FORNECEDOR', 'SAIDA_TRANSFERENCIA', 'SAIDA_CONSUMO_INTERNO', 'SAIDA_PERDA', 'SAIDA_AVARIA', 'SAIDA_FURTO',
    'SAIDA_BONIFICACAO', 'SAIDA_BRINDE', 'SAIDA_AJUSTE', 'SAIDA_INVENTARIO', 'SAIDA_PRODUCAO',
    'RESERVA_ESTOQUE', 'LIBERACAO_RESERVA', 'CANCELAMENTO'));
