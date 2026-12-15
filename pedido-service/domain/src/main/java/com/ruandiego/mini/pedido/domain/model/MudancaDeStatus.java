package com.ruandiego.mini.pedido.domain.model;

import java.time.Instant;
import java.util.Objects;

/** Uma linha do histórico do pedido: em que status entrou e quando. É a linha do tempo que o cliente vê. */
public record MudancaDeStatus(StatusPedido status, Instant em) {

    public MudancaDeStatus {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(em, "em");
    }
}
