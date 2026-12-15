-- Número que o cliente lê, linha do tempo dos status e como o pedido foi pago.

ALTER TABLE pedido
    ADD COLUMN numero                 BIGINT      NULL AFTER id,
    ADD COLUMN pagamento_metodo       VARCHAR(20) NULL AFTER desconto,
    ADD COLUMN pagamento_parcelas     INT         NULL AFTER pagamento_metodo,
    ADD COLUMN pagamento_final_cartao CHAR(4)     NULL AFTER pagamento_parcelas;

-- Pedidos que já existem: numerados na ordem em que foram feitos, a partir de 10001.
UPDATE pedido p
    JOIN (SELECT id, 10000 + ROW_NUMBER() OVER (ORDER BY criado_em, id) AS numero FROM pedido) n ON n.id = p.id
SET p.numero = n.numero;

ALTER TABLE pedido
    MODIFY COLUMN numero BIGINT NOT NULL,
    ADD CONSTRAINT uk_pedido_numero UNIQUE (numero);

-- Só serve para dar números: o AUTO_INCREMENT continua de onde os pedidos existentes pararam.
CREATE TABLE numeracao_pedido (
    numero BIGINT NOT NULL AUTO_INCREMENT,
    CONSTRAINT pk_numeracao_pedido PRIMARY KEY (numero)
) ENGINE = InnoDB AUTO_INCREMENT = 10001 DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

INSERT INTO numeracao_pedido (numero)
SELECT MAX(numero) FROM pedido HAVING MAX(numero) IS NOT NULL;

CREATE TABLE historico_pedido (
    pedido_id CHAR(36)    NOT NULL,
    posicao   INT         NOT NULL,
    status    VARCHAR(30) NOT NULL,
    em        DATETIME(6) NOT NULL,
    CONSTRAINT pk_historico_pedido PRIMARY KEY (pedido_id, posicao),
    CONSTRAINT fk_historico_pedido_pedido FOREIGN KEY (pedido_id) REFERENCES pedido (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Dos pedidos antigos só se sabe quando nasceram e quando chegaram ao status atual; o caminho no meio não foi
-- guardado e não dá para inventar.
INSERT INTO historico_pedido (pedido_id, posicao, status, em)
SELECT id, 0, 'AGUARDANDO_PAGAMENTO', criado_em FROM pedido;

INSERT INTO historico_pedido (pedido_id, posicao, status, em)
SELECT id, 1, status, atualizado_em FROM pedido WHERE status <> 'AGUARDANDO_PAGAMENTO';
