package com.ruandiego.mini.catalogo.adapters.in.mensageria;

import com.ruandiego.mini.catalogo.application.port.in.RegistrarDisponibilidadeUseCase;
import com.ruandiego.mini.catalogo.domain.model.ProdutoId;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.Instant;

/**
 * Adapter de entrada: traduz a mensagem do RabbitMQ para o use case. Sem regra nenhuma; repetição e ordem são
 * resolvidas pelo port (o aviso mais novo vence). Mensagem malformada vai direto para a fila morta, porque tentar
 * de novo não a conserta; falha de infraestrutura sobe e é tentada de novo.
 */
@Component
class DisponibilidadeAlteradaListener {

    private final RegistrarDisponibilidadeUseCase registrar;

    DisponibilidadeAlteradaListener(RegistrarDisponibilidadeUseCase registrar) {
        this.registrar = registrar;
    }

    @RabbitListener(queues = RabbitConsumoConfig.FILA_DISPONIBILIDADE)
    void aoReceber(DisponibilidadeAlteradaMensagem mensagem,
                   @Header(name = "x-trace-id", required = false) String traceId) {
        if (traceId != null) {
            MDC.put("traceId", traceId);
        }
        try {
            ProdutoId produto;
            boolean emEstoque;
            Instant ocorridoEm;
            try {
                produto = ProdutoId.de(mensagem.produtoId());
                emEstoque = mensagem.emEstoque();
                ocorridoEm = Instant.parse(mensagem.ocorridoEm());
            } catch (IllegalArgumentException | NullPointerException | DateTimeException e) {
                throw new AmqpRejectAndDontRequeueException("aviso de disponibilidade malformado: " + mensagem, e);
            }
            registrar.registrar(produto, emEstoque, ocorridoEm);
        } finally {
            MDC.remove("traceId");
        }
    }
}
