package com.ruandiego.mini.pagamento.domain.model;

import com.ruandiego.mini.kernel.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Pagamento aprovado. Só tipos simples: o evento vira JSON na outbox e é lido por outros serviços.
 * `metodo`, `parcelas` e `finalCartao` (nulo no Pix) vão junto para o pedido mostrar como foi pago sem ter de
 * perguntar a este serviço. Campos novos num evento são compatíveis: quem não os conhece ignora.
 */
public record PagamentoAprovado(String pagamentoId, String pedidoId, String clienteId, BigDecimal valor,
                                String transacaoId, String metodo, int parcelas, String finalCartao,
                                Instant ocorridoEm) implements DomainEvent {

    @Override
    public String tipo() {
        return "pagamento.aprovado";
    }
}
