package com.ruandiego.mini.pagamento.domain.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Máquina de estados do pagamento:
 *
 * PENDENTE → APROVADO | RECUSADO | EXPIRADO (expirar vale só para Pix), e APROVADO → ESTORNADO.
 * RECUSADO e EXPIRADO nunca voltam a valer como pagamento. O único caminho deles é ESTORNADO, para a aprovação
 * que o gateway confirma tarde demais: o dinheiro entrou, o pedido já foi cancelado, então ele é devolvido.
 */
public enum StatusPagamento {
    PENDENTE,
    APROVADO,
    RECUSADO,
    EXPIRADO,
    ESTORNADO;

    public Set<StatusPagamento> proximosPermitidos() {
        return switch (this) {
            case PENDENTE -> EnumSet.of(APROVADO, RECUSADO, EXPIRADO);
            case APROVADO -> EnumSet.of(ESTORNADO);
            case RECUSADO, EXPIRADO -> EnumSet.of(ESTORNADO);
            case ESTORNADO -> EnumSet.noneOf(StatusPagamento.class);
        };
    }

    /** Encerrou sem dinheiro recebido. */
    public boolean encerradoSemCobranca() {
        return this == RECUSADO || this == EXPIRADO;
    }

    public boolean podeIrPara(StatusPagamento destino) {
        return proximosPermitidos().contains(destino);
    }
}
