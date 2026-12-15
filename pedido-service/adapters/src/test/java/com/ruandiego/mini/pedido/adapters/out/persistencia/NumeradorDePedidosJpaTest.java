package com.ruandiego.mini.pedido.adapters.out.persistencia;

import com.ruandiego.mini.pedido.application.contrato.NumeradorDePedidosContrato;
import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** O numerador real (MySQL) cumpre o contrato e não repete número com várias threads pedindo ao mesmo tempo. */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MySqlDeTeste.class, PedidoRepositoryJpa.class, NumeradorDePedidosJpa.class})
class NumeradorDePedidosJpaTest extends NumeradorDePedidosContrato {

    @Autowired
    private NumeradorDePedidosJpa numerador;

    @Override
    protected NumeradorDePedidos numerador() {
        return numerador;
    }

    @Test
    void chamadasSimultaneasNaoRepetemNumero() {
        Set<Long> numeros = ConcurrentHashMap.newKeySet();

        IntStream.range(0, 200).parallel().forEach(i -> numeros.add(numerador.proximo()));

        assertThat(numeros).hasSize(200);
    }
}
