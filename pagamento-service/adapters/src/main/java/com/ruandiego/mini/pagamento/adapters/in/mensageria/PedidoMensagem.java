package com.ruandiego.mini.pagamento.adapters.in.mensageria;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Contrato JSON dos eventos `pedido.cancelado` e `pedido.pagamento-nao-aceito`. O pagamento só precisa do id
 * do pedido; cliente, status anterior e data são ignorados.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record PedidoMensagem(String pedidoId) {
}
