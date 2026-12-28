package com.ruandiego.mini.pagamento;

import com.ruandiego.mini.pagamento.application.port.in.ConferirPixPendentesUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Confere os Pix pendentes no Mercado Pago (`pagamento.pix.intervalo-de-conferencia`, em ms). Só existe com ele: no
 * gateway fake não há a quem perguntar.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "pagamento.gateway", havingValue = "mercadopago")
class ConferenciaDePixAgendador {

    private static final Logger log = LoggerFactory.getLogger(ConferenciaDePixAgendador.class);

    private final ConferirPixPendentesUseCase conferir;

    ConferenciaDePixAgendador(ConferirPixPendentesUseCase conferir) {
        this.conferir = conferir;
    }

    @Scheduled(fixedDelayString = "${pagamento.pix.intervalo-de-conferencia:5000}")
    void conferirPendentes() {
        try {
            int mudaram = conferir.conferirPendentes();
            if (mudaram > 0) {
                log.info("pix: {} pagamento(s) atualizado(s) pela consulta ao gateway", mudaram);
            }
        } catch (RuntimeException e) {
            log.warn("pix: falha ao conferir os pendentes: {}", e.getMessage());
        }
    }
}
