-- [Flyway] Valores monetários em numeric(19,2), no lugar de double precision (auditoria de 2026-12-16).
-- Ponto flutuante não representa centavos com exatidão (ex.: 0.1 + 0.2). Os valores atuais já têm 2 casas,
-- então a conversão com ROUND não altera nenhum dado. Estoque continua double (quantidade, não dinheiro).
-- Idempotente: converter numeric(19,2) para numeric(19,2) não muda nada.
ALTER TABLE public.produto ALTER COLUMN preco TYPE numeric(19,2) USING round(preco::numeric, 2);
ALTER TABLE public.produto ALTER COLUMN preco_custo TYPE numeric(19,2) USING round(preco_custo::numeric, 2);
ALTER TABLE public.plano ALTER COLUMN valor_mensal TYPE numeric(19,2) USING round(valor_mensal::numeric, 2);
