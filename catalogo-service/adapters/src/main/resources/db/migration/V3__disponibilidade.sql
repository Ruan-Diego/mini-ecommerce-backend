-- Cópia local da disponibilidade, mantida pelos eventos estoque.disponibilidade-alterada do estoque-service. Serve
-- ao filtro "Só disponíveis" da vitrine. Sem chave estrangeira para produto de propósito: o aviso pode chegar antes
-- de o produto existir aqui. avisado_em é quando a mudança aconteceu no estoque: um aviso mais antigo é ignorado.
CREATE TABLE disponibilidade_produto (
    produto_id  CHAR(36)    NOT NULL,
    em_estoque  BIT(1)      NOT NULL,
    avisado_em  DATETIME(6) NOT NULL,
    CONSTRAINT pk_disponibilidade_produto PRIMARY KEY (produto_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
