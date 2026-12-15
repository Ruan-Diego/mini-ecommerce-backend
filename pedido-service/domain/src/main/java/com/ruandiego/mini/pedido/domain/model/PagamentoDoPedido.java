package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.pedido.domain.RegraDeNegocioException;

/**
 * Como o pedido foi pago, copiado do evento `pagamento.aprovado`. É uma foto para exibir ("Cartão final 1112 · 3×"):
 * o dono do pagamento é o pagamento-service, e por isso o método é só um texto aqui, sem regra em cima dele.
 * `finalCartao` é nulo no Pix.
 */
public record PagamentoDoPedido(String metodo, int parcelas, String finalCartao) {

    public PagamentoDoPedido {
        if (metodo == null || metodo.isBlank()) {
            throw new RegraDeNegocioException("o resumo do pagamento precisa do método");
        }
        if (parcelas < 1) {
            throw new RegraDeNegocioException("o pagamento tem pelo menos 1 parcela");
        }
    }
}
