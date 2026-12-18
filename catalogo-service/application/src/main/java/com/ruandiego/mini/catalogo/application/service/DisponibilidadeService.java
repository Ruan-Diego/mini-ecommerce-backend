package com.ruandiego.mini.catalogo.application.service;

import com.ruandiego.mini.catalogo.application.port.in.RegistrarDisponibilidadeUseCase;
import com.ruandiego.mini.catalogo.application.port.out.Disponibilidades;
import com.ruandiego.mini.catalogo.domain.model.ProdutoId;

import java.time.Instant;
import java.util.Objects;

/** Mantém a cópia local da disponibilidade em dia com os avisos do estoque-service. */
public class DisponibilidadeService implements RegistrarDisponibilidadeUseCase {

    private final Disponibilidades disponibilidades;

    public DisponibilidadeService(Disponibilidades disponibilidades) {
        this.disponibilidades = Objects.requireNonNull(disponibilidades, "disponibilidades");
    }

    @Override
    public void registrar(ProdutoId produto, boolean emEstoque, Instant ocorridoEm) {
        Objects.requireNonNull(produto, "produto");
        Objects.requireNonNull(ocorridoEm, "ocorridoEm");
        disponibilidades.registrar(produto, emEstoque, ocorridoEm);
    }
}
