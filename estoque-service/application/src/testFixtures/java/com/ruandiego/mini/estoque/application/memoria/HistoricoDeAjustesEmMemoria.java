package com.ruandiego.mini.estoque.application.memoria;

import com.ruandiego.mini.estoque.application.port.out.HistoricoDeAjustes;
import com.ruandiego.mini.estoque.domain.model.Ajuste;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;

import java.util.ArrayList;
import java.util.List;

/** Adapter em memória do histórico de ajustes. */
public class HistoricoDeAjustesEmMemoria implements HistoricoDeAjustes {

    private final List<Ajuste> ajustes = new ArrayList<>();

    @Override
    public void registrar(Ajuste ajuste) {
        ajustes.add(ajuste);
    }

    @Override
    public List<Ajuste> doProduto(ProdutoId produto, int limite) {
        return ajustes.reversed().stream().filter(a -> a.produtoId().equals(produto)).limit(limite).toList();
    }

    public void limpar() {
        ajustes.clear();
    }
}
