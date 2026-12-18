package com.ruandiego.mini.pedido.adapters.in.mensageria;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ruandiego.mini.pedido.domain.model.PagamentoDoPedido;

import java.math.BigDecimal;

/**
 * Contrato JSON dos eventos `pagamento.aprovado` e `pagamento.estornado` (publicados pelo pagamento-service).
 * Só os campos que o pedido usa; o resto (id do pagamento, transação, data) é ignorado. `metodo`, `parcelas` e
 * `finalCartao` só vêm no aprovado, e faltam em mensagens publicadas antes de o evento trazê-los.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record PagamentoMensagem(String pedidoId, String clienteId, BigDecimal valor, String metodo, Integer parcelas,
                         String finalCartao) {

    PagamentoDoPedido resumo() {
        return metodo == null ? null : new PagamentoDoPedido(metodo, parcelas == null ? 1 : parcelas, finalCartao);
    }
}
