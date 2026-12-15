package com.ruandiego.mini.pedido.application.contrato;

import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Contrato do port NumeradorDePedidos. */
public abstract class NumeradorDePedidosContrato {

    protected abstract NumeradorDePedidos numerador();

    @Test
    void cadaChamadaDaUmNumeroMaiorQueOAnteriorEAcimaDeDezMil() {
        long primeiro = numerador().proximo();
        long segundo = numerador().proximo();

        assertThat(primeiro).isGreaterThan(10_000);
        assertThat(segundo).isGreaterThan(primeiro);
    }
}
