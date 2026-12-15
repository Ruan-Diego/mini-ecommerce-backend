package com.ruandiego.mini.estoque.application.port.in;

import com.ruandiego.mini.estoque.domain.model.ItemEstoque;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;
import java.util.Collection;
import java.util.List;

public interface ConsultarEstoqueUseCase {

    /** @throws com.ruandiego.mini.estoque.application.NaoEncontradoException se o produto não tem estoque cadastrado */
    ItemEstoque consultar(ProdutoId produto);

    /** Quantos produtos cabem numa consulta em lote (o maior tamanho de página do catálogo). */
    int MAXIMO_POR_CONSULTA = 100;

    /**
     * Saldo de vários produtos de uma vez, para uma página de cards. Quem não tem estoque cadastrado não aparece na
     * resposta: numa lista, a falta de um não pode virar erro para todos.
     */
    List<ItemEstoque> consultarVarios(Collection<ProdutoId> produtos);
}
