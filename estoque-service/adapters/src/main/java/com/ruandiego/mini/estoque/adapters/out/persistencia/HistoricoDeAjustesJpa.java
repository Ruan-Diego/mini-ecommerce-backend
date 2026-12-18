package com.ruandiego.mini.estoque.adapters.out.persistencia;

import com.ruandiego.mini.estoque.application.port.out.HistoricoDeAjustes;
import com.ruandiego.mini.estoque.domain.model.Ajuste;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Adapter real do histórico de ajustes. Grava na transação do use case: ou o saldo muda e o motivo fica registrado,
 * ou nenhum dos dois.
 */
@Component
public class HistoricoDeAjustesJpa implements HistoricoDeAjustes {

    private final AjusteJpaRepository jpa;

    HistoricoDeAjustesJpa(AjusteJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void registrar(Ajuste ajuste) {
        jpa.save(AjusteJpa.de(ajuste));
    }

    @Override
    public List<Ajuste> doProduto(ProdutoId produto, int limite) {
        return jpa.findByProdutoIdOrderBySeqDesc(produto.toString(), Limit.of(limite)).stream()
                .map(AjusteJpa::paraDominio).toList();
    }
}
