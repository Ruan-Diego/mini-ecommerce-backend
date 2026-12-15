-- Histórico dos ajustes manuais do saldo, com o motivo. Só recebe INSERT. `seq` dá a ordem de gravação: dois ajustes
-- no mesmo instante continuam em ordem. Os ajustes de antes desta tabela ficaram só na outbox e não são recuperados.
CREATE TABLE ajuste_estoque (
    seq                BIGINT      NOT NULL AUTO_INCREMENT,
    produto_id         CHAR(36)    NOT NULL,
    tipo               VARCHAR(10) NOT NULL,
    quantidade         INT         NOT NULL,
    disponivel_antes   INT         NOT NULL,
    disponivel_depois  INT         NOT NULL,
    ajustado_em        DATETIME(6) NOT NULL,
    CONSTRAINT pk_ajuste_estoque PRIMARY KEY (seq),
    CONSTRAINT ck_ajuste_estoque_tipo CHECK (tipo IN ('ENTRADA', 'PERDA', 'CORRECAO'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX ix_ajuste_estoque_produto ON ajuste_estoque (produto_id, seq);

-- O evento estoque.disponibilidade-alterada só sai quando a disponibilidade muda. Quem já tinha saldo antes dele
-- existir é anunciado uma vez, aqui, pela própria outbox: o relay envia depois do commit, como qualquer evento.
INSERT INTO outbox (id, tipo, payload, criada_em)
SELECT UUID(),
       'estoque.disponibilidade-alterada',
       JSON_OBJECT('produtoId', produto_id, 'emEstoque', CAST('true' AS JSON),
                   'ocorridoEm', DATE_FORMAT(atualizado_em, '%Y-%m-%dT%H:%i:%s.%fZ')),
       NOW(6)
FROM item_estoque
WHERE disponivel > 0;
