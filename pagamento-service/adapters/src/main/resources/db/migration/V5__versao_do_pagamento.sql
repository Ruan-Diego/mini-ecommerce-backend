-- Trava otimista (@Version): impede que o webhook e o job de expiração sobrescrevam um ao outro.
ALTER TABLE pagamento ADD COLUMN versao BIGINT NOT NULL DEFAULT 0;
