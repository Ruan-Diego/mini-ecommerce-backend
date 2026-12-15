package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.kernel.DomainEvent;

import java.time.Instant;

/**
 * Um pagamento foi aprovado para um pedido que já estava cancelado. O pedido não muda de status; o evento existe
 * para o pagamento-service devolver o dinheiro.
 */
public record PagamentoNaoAceito(String pedidoId, String clienteId, Instant ocorridoEm) implements DomainEvent {

    @Override
    public String tipo() {
        return "pedido.pagamento-nao-aceito";
    }
}
