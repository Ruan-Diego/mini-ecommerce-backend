package com.ruandiego.mini.pedido.application.port.out;

/**
 * Port de saída que dá o próximo número de pedido. Os números só crescem e nunca se repetem, mas podem ter buracos:
 * um pedido que falhou no meio leva o número dele embora. Exigir sequência sem buraco obrigaria a criar um pedido
 * de cada vez, e para o cliente o número só precisa ser curto e único.
 */
public interface NumeradorDePedidos {

    long proximo();
}
