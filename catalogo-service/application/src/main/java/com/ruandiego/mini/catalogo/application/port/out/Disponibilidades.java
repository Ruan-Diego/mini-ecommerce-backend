package com.ruandiego.mini.catalogo.application.port.out;

import com.ruandiego.mini.catalogo.domain.model.ProdutoId;

import java.time.Instant;

/**
 * Port de saída: o que o catálogo sabe da disponibilidade de cada produto. É uma cópia do que o estoque-service
 * publica, fora do agregado Produto: o saldo não é assunto do catálogo, e o aviso pode chegar antes do produto.
 */
public interface Disponibilidades {

    /** Guarda o aviso, a menos que já exista um mais novo (`ocorridoEm` maior) para o mesmo produto. */
    void registrar(ProdutoId produto, boolean emEstoque, Instant ocorridoEm);

    /** Produto sem nenhum aviso conta como indisponível: nunca teve saldo. */
    boolean emEstoque(ProdutoId produto);
}
