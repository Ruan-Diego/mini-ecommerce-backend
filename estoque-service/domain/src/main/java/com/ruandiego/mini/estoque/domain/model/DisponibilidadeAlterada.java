package com.ruandiego.mini.estoque.domain.model;

import com.ruandiego.mini.kernel.DomainEvent;

import java.time.Instant;

/**
 * O produto passou a ter (ou deixou de ter) unidades para vender. Só sai quando a resposta muda de sim para não ou
 * de não para sim: quem consome (o catálogo, para o filtro "Só disponíveis") não precisa saber o saldo exato.
 */
public record DisponibilidadeAlterada(String produtoId, boolean emEstoque, Instant ocorridoEm) implements DomainEvent {

    @Override
    public String tipo() {
        return "estoque.disponibilidade-alterada";
    }
}
