package com.ruandiego.mini.pedido.application.memoria;

import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;

import java.util.concurrent.atomic.AtomicLong;

/** Adapter em memória do NumeradorDePedidos: conta a partir de 10001, como o banco. */
public class NumeradorDePedidosEmMemoria implements NumeradorDePedidos {

    private final AtomicLong ultimo = new AtomicLong(10_000);

    @Override
    public long proximo() {
        return ultimo.incrementAndGet();
    }
}
