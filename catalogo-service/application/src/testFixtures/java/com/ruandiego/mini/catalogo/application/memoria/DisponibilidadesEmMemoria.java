package com.ruandiego.mini.catalogo.application.memoria;

import com.ruandiego.mini.catalogo.application.port.out.Disponibilidades;
import com.ruandiego.mini.catalogo.domain.model.ProdutoId;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Adapter em memória das disponibilidades. */
public class DisponibilidadesEmMemoria implements Disponibilidades {

    private record Aviso(boolean emEstoque, Instant ocorridoEm) {
    }

    private final Map<ProdutoId, Aviso> avisos = new HashMap<>();

    @Override
    public void registrar(ProdutoId produto, boolean emEstoque, Instant ocorridoEm) {
        avisos.merge(produto, new Aviso(emEstoque, ocorridoEm),
                (atual, novo) -> novo.ocorridoEm().isBefore(atual.ocorridoEm()) ? atual : novo);
    }

    @Override
    public boolean emEstoque(ProdutoId produto) {
        Aviso aviso = avisos.get(produto);
        return aviso != null && aviso.emEstoque();
    }

    public void limpar() {
        avisos.clear();
    }
}
