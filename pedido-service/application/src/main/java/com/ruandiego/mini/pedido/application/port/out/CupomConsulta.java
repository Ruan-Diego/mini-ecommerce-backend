package com.ruandiego.mini.pedido.application.port.out;

import com.ruandiego.mini.kernel.Dinheiro;

import java.util.Optional;

/**
 * Port de saída para conferir um cupom. A regra do cupom (validade, mínimo, tipo) é do carrinho-service; o pedido
 * só pergunta quanto ele desconta agora, e nunca confia no desconto enviado pelo navegador.
 */
public interface CupomConsulta {

    /**
     * Quanto o cupom desconta deste subtotal, ou vazio se ele não existe ou não vale para esta compra.
     *
     * @throws com.ruandiego.mini.pedido.application.ServicoIndisponivelException se o carrinho-service não respondeu
     */
    Optional<Dinheiro> desconto(String codigo, Dinheiro subtotal);
}
