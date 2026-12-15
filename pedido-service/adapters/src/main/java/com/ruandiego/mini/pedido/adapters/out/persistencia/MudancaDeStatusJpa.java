package com.ruandiego.mini.pedido.adapters.out.persistencia;

import com.ruandiego.mini.pedido.domain.model.StatusPedido;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;

/** Linha da tabela historico_pedido. */
@Embeddable
class MudancaDeStatusJpa {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPedido status;

    @Column(nullable = false, columnDefinition = "datetime(6)")
    private Instant em;

    protected MudancaDeStatusJpa() {
        // exigido pelo JPA
    }

    MudancaDeStatusJpa(StatusPedido status, Instant em) {
        this.status = status;
        this.em = em;
    }

    StatusPedido getStatus() {
        return status;
    }

    Instant getEm() {
        return em;
    }
}
