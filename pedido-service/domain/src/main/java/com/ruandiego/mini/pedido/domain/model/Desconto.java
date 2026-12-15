package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.RegraDeNegocioException;

import java.util.Objects;

/**
 * O cupom usado na compra, congelado: o código e quanto ele tirou do subtotal. Como o preço dos itens, não muda
 * depois: se o cupom vencer ou for alterado, o pedido já feito continua valendo o que foi combinado.
 */
public record Desconto(String cupom, Dinheiro valor) {

    public Desconto {
        if (cupom == null || cupom.isBlank()) {
            throw new RegraDeNegocioException("o desconto precisa do código do cupom");
        }
        cupom = cupom.strip();
        Objects.requireNonNull(valor, "valor");
        if (!valor.ehPositivo()) {
            throw new RegraDeNegocioException("o desconto deve ser maior que zero");
        }
    }
}
