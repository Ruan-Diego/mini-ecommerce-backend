package com.ruandiego.mini.pagamento.domain.model;

import com.ruandiego.mini.pagamento.domain.RegraDeNegocioException;

/**
 * O que sobra do cartão depois da cobrança: os 4 últimos dígitos (para o cliente reconhecer qual usou) e em
 * quantas vezes foi dividido. O número completo não cabe aqui de propósito: quem o tem é só a requisição.
 *
 * `finalDoNumero` é nulo apenas em pagamentos gravados antes de o campo existir.
 */
public record CartaoUsado(String finalDoNumero, int parcelas) {

    /** A loja divide em até 3 vezes sem juros. */
    public static final int MAXIMO_DE_PARCELAS = 3;

    public CartaoUsado {
        if (parcelas < 1 || parcelas > MAXIMO_DE_PARCELAS) {
            throw new RegraDeNegocioException("o cartão pode ser dividido em 1 a " + MAXIMO_DE_PARCELAS + " parcelas");
        }
        if (finalDoNumero != null && !finalDoNumero.matches("[0-9]{4}")) {
            throw new RegraDeNegocioException("o final do cartão tem 4 dígitos");
        }
    }

    /** Extrai o final do número. A mensagem de erro nunca repete o que foi digitado. */
    public static CartaoUsado de(String numero, int parcelas) {
        if (numero == null || !numero.matches("[0-9]{13,19}")) {
            throw new RegraDeNegocioException("número do cartão deve ter de 13 a 19 dígitos");
        }
        return new CartaoUsado(numero.substring(numero.length() - 4), parcelas);
    }
}
