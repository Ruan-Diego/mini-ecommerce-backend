-- Como o cartão foi usado: em quantas vezes e os 4 últimos dígitos (o número completo continua fora do banco).
-- Pagamentos antigos foram todos à vista; o final deles não foi guardado, então fica nulo.
ALTER TABLE pagamento
    ADD COLUMN parcelas     INT     NOT NULL DEFAULT 1 AFTER valor,
    ADD COLUMN final_cartao CHAR(4) NULL AFTER parcelas,
    ADD CONSTRAINT ck_pagamento_parcelas CHECK (parcelas BETWEEN 1 AND 3),
    ADD CONSTRAINT ck_pagamento_pix_a_vista CHECK (metodo <> 'PIX' OR (parcelas = 1 AND final_cartao IS NULL));
