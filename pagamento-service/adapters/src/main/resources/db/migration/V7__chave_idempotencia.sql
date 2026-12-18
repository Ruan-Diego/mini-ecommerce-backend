-- Qual recurso cada Idempotency-Key criou. A chave primária (cliente, chave) é o que faz a requisição repetida
-- esperar a primeira e devolver o mesmo resultado. `impressao` (SHA-256) diz se a repetição trouxe a mesma requisição.
-- A chave é comparada byte a byte (ascii_bin): "abc" e "ABC" são chaves diferentes.
CREATE TABLE chave_idempotencia (
    cliente_id VARCHAR(64)                                     NOT NULL,
    chave      VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    recurso_id CHAR(36)                                        NOT NULL,
    impressao  CHAR(64)                                        NOT NULL,
    criada_em  DATETIME(6)                                     NOT NULL,
    CONSTRAINT pk_chave_idempotencia PRIMARY KEY (cliente_id, chave)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
