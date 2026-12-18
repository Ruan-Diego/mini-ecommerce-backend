package com.ruandiego.mini.carrinho.application.port.in;

import com.ruandiego.mini.kernel.Dinheiro;

/**
 * Quanto um cupom desconta de um subtotal, sem carrinho no meio. Existe para o pedido-service conferir o cupom na
 * hora da compra: a regra do cupom é do carrinho, e o pedido não confia no desconto que o navegador diz ter visto.
 */
public interface CalcularDescontoUseCase {

    /**
     * @throws com.ruandiego.mini.carrinho.application.NaoEncontradoException se o código não existe
     * @throws com.ruandiego.mini.carrinho.domain.RegraDeNegocioException se vencido ou abaixo do mínimo
     */
    Desconto calcular(String codigo, Dinheiro subtotal);

    record Desconto(String codigo, Dinheiro valor) {
    }
}
