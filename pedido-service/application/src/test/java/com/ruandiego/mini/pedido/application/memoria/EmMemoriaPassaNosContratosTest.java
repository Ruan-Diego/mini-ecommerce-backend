package com.ruandiego.mini.pedido.application.memoria;

import com.ruandiego.mini.pedido.application.contrato.ChavesDeIdempotenciaContrato;
import com.ruandiego.mini.pedido.application.contrato.MensagensProcessadasContrato;
import com.ruandiego.mini.pedido.application.contrato.NumeradorDePedidosContrato;
import com.ruandiego.mini.pedido.application.contrato.OutboxContrato;
import com.ruandiego.mini.pedido.application.contrato.PedidoRepositoryContrato;
import com.ruandiego.mini.pedido.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pedido.application.port.out.MensagensProcessadas;
import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;
import com.ruandiego.mini.pedido.application.port.out.Outbox;
import com.ruandiego.mini.pedido.application.port.out.PedidoRepository;
import com.ruandiego.mini.pedido.application.port.out.PublicadorEventos;

/** Os adapters em memória passam nos mesmos contratos que os adapters JPA reais. */
class EmMemoriaPassaNosContratosTest {

    static class Chaves extends ChavesDeIdempotenciaContrato {
        private final ChavesDeIdempotenciaEmMemoria chaves = new ChavesDeIdempotenciaEmMemoria();

        @Override
        protected ChavesDeIdempotencia chaves() {
            return chaves;
        }
    }

    static class Pedidos extends PedidoRepositoryContrato {
        private final PedidoRepositoryEmMemoria repositorio = new PedidoRepositoryEmMemoria();

        @Override
        protected PedidoRepository pedidos() {
            return repositorio;
        }
    }

    static class OutboxEmMemoriaContrato extends OutboxContrato {
        private final OutboxEmMemoria outbox = new OutboxEmMemoria();

        @Override
        protected PublicadorEventos publicador() {
            return outbox;
        }

        @Override
        protected Outbox outbox() {
            return outbox;
        }
    }

    static class Numerador extends NumeradorDePedidosContrato {
        private final NumeradorDePedidosEmMemoria numerador = new NumeradorDePedidosEmMemoria();

        @Override
        protected NumeradorDePedidos numerador() {
            return numerador;
        }
    }

    static class Processadas extends MensagensProcessadasContrato {
        private final MensagensProcessadasEmMemoria registro = new MensagensProcessadasEmMemoria();

        @Override
        protected MensagensProcessadas processadas() {
            return registro;
        }
    }
}
