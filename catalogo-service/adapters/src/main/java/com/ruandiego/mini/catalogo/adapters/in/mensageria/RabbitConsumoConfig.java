package com.ruandiego.mini.catalogo.adapters.in.mensageria;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia do catálogo como consumidor: a fila própria `catalogo.disponibilidade`, ligada à exchange `mini.events`
 * pela chave `estoque.disponibilidade-alterada`, e a fila morta dela. Mesma política das outras filas do projeto:
 * esgotadas as 3 tentativas, a mensagem vai para a DLQ pela exchange `mini.events.dlx`.
 */
@Configuration(proxyBeanMethods = false)
class RabbitConsumoConfig {

    static final String EXCHANGE_EVENTOS = "mini.events";
    static final String EXCHANGE_MORTAS = "mini.events.dlx";
    static final String CHAVE_DISPONIBILIDADE = "estoque.disponibilidade-alterada";
    static final String FILA_DISPONIBILIDADE = "catalogo.disponibilidade";
    static final String FILA_DISPONIBILIDADE_DLQ = "catalogo.disponibilidade.dlq";

    @Bean
    Queue filaDisponibilidade() {
        return QueueBuilder.durable(FILA_DISPONIBILIDADE)
                .deadLetterExchange(EXCHANGE_MORTAS)
                .deadLetterRoutingKey(FILA_DISPONIBILIDADE)
                .build();
    }

    @Bean
    Queue filaDisponibilidadeDlq() {
        return QueueBuilder.durable(FILA_DISPONIBILIDADE_DLQ).build();
    }

    @Bean
    DirectExchange exchangeMortas() {
        return new DirectExchange(EXCHANGE_MORTAS, true, false);
    }

    @Bean
    Binding ligacaoDisponibilidade() {
        return new Binding(FILA_DISPONIBILIDADE, Binding.DestinationType.QUEUE, EXCHANGE_EVENTOS,
                CHAVE_DISPONIBILIDADE, null);
    }

    @Bean
    Binding ligacaoDaFilaMorta(Queue filaDisponibilidadeDlq, DirectExchange exchangeMortas) {
        return BindingBuilder.bind(filaDisponibilidadeDlq).to(exchangeMortas).with(FILA_DISPONIBILIDADE);
    }

    /** JSON em vez da serialização Java padrão. O tipo vem do parâmetro do listener, não de um cabeçalho do publicador. */
    @Bean
    MessageConverter conversorJson(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
