package com.ruandiego.mini.catalogo.application.port.in;

import com.ruandiego.mini.catalogo.domain.model.ProdutoId;

import java.time.Instant;

/**
 * O estoque-service avisou que um produto esgotou ou voltou a ter saldo. O catálogo guarda só essa resposta (sim ou
 * não), para filtrar a vitrine sem perguntar ao estoque a cada busca.
 */
public interface RegistrarDisponibilidadeUseCase {

    /** Aviso repetido ou mais antigo que o último registrado não muda nada: a entrega pode repetir ou atrasar. */
    void registrar(ProdutoId produto, boolean emEstoque, Instant ocorridoEm);
}
