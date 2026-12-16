-- [Flyway] Item do pedido: quantidade já recebida, para compra recebida em partes (regra 111, decidida em 2026-12-10).
-- Idempotente: só cria o que ainda não existe (o ddl-auto=update do dev pode ter criado a coluna antes).
ALTER TABLE public.item_pedido ADD COLUMN IF NOT EXISTS quantidade_recebida double precision NOT NULL DEFAULT 0;

-- Compra que já deu entrada no estoque, ou já foi devolvida, recebeu tudo: preenche o recebido com o pedido.
UPDATE public.item_pedido i
   SET quantidade_recebida = i.quantidade
  FROM public.pedido p
 WHERE p.id = i.pedido_id
   AND p.tipo_pedido = 'COMPRA'
   AND (p.estoque_baixado = true OR p.status_pedido = 'DEVOLVIDO')
   AND i.quantidade_recebida = 0;

ALTER TABLE public.item_pedido DROP CONSTRAINT IF EXISTS item_pedido_quantidade_recebida_check;
ALTER TABLE public.item_pedido ADD CONSTRAINT item_pedido_quantidade_recebida_check CHECK (quantidade_recebida >= 0 AND quantidade_recebida <= quantidade);
