-- O cupom usado na compra e quanto ele descontou, congelados no pedido. total = itens - desconto + frete.
ALTER TABLE pedido
    ADD COLUMN cupom_codigo VARCHAR(40) NULL,
    ADD COLUMN desconto DECIMAL(12, 2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_pedido_desconto CHECK (desconto >= 0);
