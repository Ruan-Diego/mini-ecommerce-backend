-- Tamanho e peso do produto embalado, para o frete. Opcionais: sem elas, o pedido cota com um pacote padrão.
ALTER TABLE produto
    ADD COLUMN altura_cm INT NULL,
    ADD COLUMN largura_cm INT NULL,
    ADD COLUMN comprimento_cm INT NULL,
    ADD COLUMN peso_gramas INT NULL,
    ADD CONSTRAINT ck_produto_medidas CHECK (
        (altura_cm IS NULL AND largura_cm IS NULL AND comprimento_cm IS NULL AND peso_gramas IS NULL)
        OR (altura_cm > 0 AND largura_cm > 0 AND comprimento_cm > 0 AND peso_gramas > 0));
