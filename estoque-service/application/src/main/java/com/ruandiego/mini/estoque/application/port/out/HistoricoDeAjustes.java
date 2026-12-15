package com.ruandiego.mini.estoque.application.port.out;

import com.ruandiego.mini.estoque.domain.model.Ajuste;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;

import java.util.List;

/** Port de saída: o registro dos ajustes manuais. Só se acrescenta e se consulta; nada é alterado ou apagado. */
public interface HistoricoDeAjustes {

    void registrar(Ajuste ajuste);

    /** Os `limite` ajustes mais recentes do produto, do mais novo para o mais antigo (na ordem em que aconteceram). */
    List<Ajuste> doProduto(ProdutoId produto, int limite);
}
