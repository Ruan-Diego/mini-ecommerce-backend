package com.ruandiego.mini.catalogo.adapters.in.mensageria;

import com.ruandiego.mini.catalogo.application.memoria.DisponibilidadesEmMemoria;
import com.ruandiego.mini.catalogo.application.service.DisponibilidadeService;
import com.ruandiego.mini.catalogo.domain.model.ProdutoId;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** O listener sobre o service real e o adapter em memória, sem broker. */
class DisponibilidadeAlteradaListenerTest {

    private static final ProdutoId ORBE = new ProdutoId(UUID.randomUUID());

    private final DisponibilidadesEmMemoria disponibilidades = new DisponibilidadesEmMemoria();
    private final DisponibilidadeAlteradaListener listener =
            new DisponibilidadeAlteradaListener(new DisponibilidadeService(disponibilidades));

    private void receber(String produto, Boolean emEstoque, String ocorridoEm) {
        listener.aoReceber(new DisponibilidadeAlteradaMensagem(produto, emEstoque, ocorridoEm), "trace-1");
    }

    @Test
    void registraOAviso() {
        receber(ORBE.toString(), true, "2026-12-15T12:00:00.123456Z");
        assertThat(disponibilidades.emEstoque(ORBE)).isTrue();

        receber(ORBE.toString(), false, "2026-12-15T12:05:00Z");
        assertThat(disponibilidades.emEstoque(ORBE)).isFalse();
    }

    @Test
    void mensagemMalformadaEhRejeitadaSemVoltarParaAFila() {
        assertThatThrownBy(() -> receber("nao-e-uuid", true, "2026-12-15T12:00:00Z"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> receber(ORBE.toString(), null, "2026-12-15T12:00:00Z"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> receber(ORBE.toString(), true, "ontem"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> receber(ORBE.toString(), true, null))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
