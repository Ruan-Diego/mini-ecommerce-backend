package com.ruandiego.mini.estoque.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Um ajuste manual do saldo, como fica no histórico: o motivo, a quantidade pedida e o saldo vendável antes e
 * depois. É um fato passado, por isso não tem como ser alterado.
 */
public record Ajuste(ProdutoId produtoId, TipoDeAjuste tipo, int quantidade, int disponivelAntes, int disponivelDepois,
                     Instant em) {

    public Ajuste {
        Objects.requireNonNull(produtoId, "produtoId");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(em, "em");
    }
}
