package com.ruandiego.mini.catalogo.adapters.out.persistencia;

import com.ruandiego.mini.catalogo.application.port.out.Disponibilidades;
import com.ruandiego.mini.catalogo.domain.model.ProdutoId;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/** Adapter real das disponibilidades: uma linha por produto, com o último aviso do estoque-service. */
@Repository
public class DisponibilidadesJpa implements Disponibilidades {

    private final DisponibilidadeJpaRepository jpa;

    DisponibilidadesJpa(DisponibilidadeJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void registrar(ProdutoId produto, boolean emEstoque, Instant ocorridoEm) {
        jpa.registrar(produto.toString(), emEstoque, ocorridoEm);
    }

    @Override
    public boolean emEstoque(ProdutoId produto) {
        return jpa.findById(produto.toString()).map(DisponibilidadeJpa::isEmEstoque).orElse(false);
    }
}
