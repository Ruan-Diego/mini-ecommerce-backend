package com.ruandiego.mini.catalogo.application.port.in;

import com.ruandiego.mini.catalogo.domain.model.ProdutoId;

/** Admin: devolve à vitrine um produto desativado. Reativar um produto já ativo não é erro. */
public interface ReativarProdutoUseCase {

    /** @throws com.ruandiego.mini.catalogo.application.NaoEncontradoException se o produto não existir */
    void reativar(ProdutoId id);
}
