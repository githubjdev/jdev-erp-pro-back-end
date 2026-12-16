-- Pedido de compra ganha o status RECEBIDO: é nele que a entrada de estoque acontece (regra de mercado, decidida em 2026-12-10).
-- A lista do CHECK é a da migração inicial, mais RECEBIDO.
ALTER TABLE public.pedido DROP CONSTRAINT IF EXISTS pedido_status_pedido_check;
ALTER TABLE public.pedido ADD CONSTRAINT pedido_status_pedido_check CHECK (status_pedido IN ('AGUARDANDO_PAGAMENTO', 'PAGAMENTO_APROVADO', 'PAGAMENTO_RECUSADO', 'EM_SEPARACAO', 'SEPARADO', 'FATURADO', 'AGUARDANDO_ENVIO', 'ENVIADO', 'EM_TRANSPORTE', 'ENTREGUE', 'CANCELADO', 'DEVOLVIDO', 'REEMBOLSADO', 'RECEBIDO'));
