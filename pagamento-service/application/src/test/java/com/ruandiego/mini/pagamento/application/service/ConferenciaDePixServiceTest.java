package com.ruandiego.mini.pagamento.application.service;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pagamento.application.ServicoIndisponivelException;
import com.ruandiego.mini.pagamento.application.memoria.ChavesDeIdempotenciaEmMemoria;
import com.ruandiego.mini.pagamento.application.memoria.EventosDoGatewayProcessadosEmMemoria;
import com.ruandiego.mini.pagamento.application.memoria.GatewayPagamentoEmMemoria;
import com.ruandiego.mini.pagamento.application.memoria.OutboxEmMemoria;
import com.ruandiego.mini.pagamento.application.memoria.PagamentoRepositoryEmMemoria;
import com.ruandiego.mini.pagamento.application.memoria.PedidosCanceladosEmMemoria;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;
import com.ruandiego.mini.pagamento.domain.model.Pagamento;
import com.ruandiego.mini.pagamento.domain.model.PagamentoId;
import com.ruandiego.mini.pagamento.domain.model.PedidoId;
import com.ruandiego.mini.pagamento.domain.model.StatusPagamento;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** O Pix confirmado por consulta, sem webhook: o caso de quem roda na própria máquina. */
class ConferenciaDePixServiceTest {

    private static final Instant T0 = Instant.parse("2026-11-20T10:00:00Z");

    private final PagamentoRepositoryEmMemoria pagamentos = new PagamentoRepositoryEmMemoria();
    private final GatewayPagamentoEmMemoria gateway = new GatewayPagamentoEmMemoria() {
        @Override
        public Optional<Evento> consultarEvento(String transacaoId) {
            if (transacaoId.equals("tx-com-erro")) {
                throw new ServicoIndisponivelException("fora do ar", null);
            }
            return super.consultarEvento(transacaoId);
        }
    };
    private final PagamentoService pagamentoService = new PagamentoService(pagamentos, gateway,
            new EventosDoGatewayProcessadosEmMemoria(), new PedidosCanceladosEmMemoria(),
            new ChavesDeIdempotenciaEmMemoria(), new OutboxEmMemoria(), Clock.fixed(T0.plusSeconds(60), ZoneOffset.UTC));
    private final ConferenciaDePixService conferencia = new ConferenciaDePixService(pagamentos, gateway, pagamentoService);

    private PagamentoId pix(String transacao, Instant criadoEm) {
        Pagamento pagamento = Pagamento.pix(PagamentoId.novo(), new PedidoId(UUID.randomUUID()), new ClienteId("ana"),
                Dinheiro.de("50.00"), criadoEm);
        pagamento.vincularTransacao(transacao);
        pagamento.definirCodigoPix("PIX-" + transacao);
        pagamentos.salvar(pagamento);
        return pagamento.id();
    }

    private StatusPagamento status(PagamentoId id) {
        return pagamentos.buscarPorId(id).orElseThrow().status();
    }

    @Test
    void aprovaOPagoEDeixaOPendenteComoEsta() {
        PagamentoId pago = pix("tx-pago", T0);
        PagamentoId pendente = pix("tx-pendente", T0);
        gateway.definirEvento("tx-pago", Evento.APROVADO);

        assertThat(conferencia.conferirPendentes()).isEqualTo(1);

        assertThat(status(pago)).isEqualTo(StatusPagamento.APROVADO);
        assertThat(status(pendente)).isEqualTo(StatusPagamento.PENDENTE);
        assertThat(conferencia.conferirPendentes()).isZero();
    }

    @Test
    void falhaNumaConsultaNaoImpedeAsOutras() {
        PagamentoId comErro = pix("tx-com-erro", T0);
        PagamentoId pago = pix("tx-pago", T0.plusSeconds(1));
        gateway.definirEvento("tx-pago", Evento.APROVADO);

        assertThat(conferencia.conferirPendentes()).isEqualTo(1);

        assertThat(status(comErro)).isEqualTo(StatusPagamento.PENDENTE);
        assertThat(status(pago)).isEqualTo(StatusPagamento.APROVADO);
    }
}
