package com.ruandiego.mini.pedido.adapters.out.frete;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.ServicoIndisponivelException;
import com.ruandiego.mini.pedido.application.port.out.CalculadoraFrete;
import com.ruandiego.mini.pedido.domain.model.Frete;
import com.ruandiego.mini.pedido.domain.model.Volume;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Decorator do port CalculadoraFrete: chama a transportadora com retry e circuit breaker (Resilience4j) e, se ela não
 * responder, cai no frete fixo. Assim uma transportadora fora do ar nunca impede a compra. O timeout fica no cliente
 * HTTP do {@link MelhorEnvioAdapter}.
 *
 * O retry cuida da falha passageira. O circuito cuida da falha que dura: depois de muitas seguidas, ele abre e as
 * cotações vão direto para o frete fixo, sem cada cliente esperar o timeout de todas as tentativas. Passado o tempo de
 * espera, algumas chamadas são deixadas passar para ver se ela voltou. O circuito fica dentro do retry, então conta
 * cada tentativa; aberto, não há o que repetir.
 *
 * O fallback devolve os códigos do frete fixo ("padrao", "expresso"), que a cotação e a criação do pedido usam do mesmo
 * jeito. Se a transportadora voltar entre a cotação e a criação, o código escolhido deixa de existir e o pedido é
 * recusado com "opção de frete inválida": o cliente cota de novo (comportamento já coberto pelo use case).
 */
public class FreteComFallback implements CalculadoraFrete {

    private static final Logger LOG = LoggerFactory.getLogger(FreteComFallback.class);

    /**
     * @param janela        quantas das últimas tentativas contam; com todas elas na conta, metade de falhas abre
     * @param tempoAberto   quanto tempo fica sem chamar a transportadora antes de testar de novo
     * @param chamadasTeste quantas chamadas passam no teste; se metade falhar, abre outra vez
     */
    public record Circuito(int janela, Duration tempoAberto, int chamadasTeste) {

        public static final Circuito PADRAO = new Circuito(10, Duration.ofSeconds(30), 2);
    }

    private final CalculadoraFrete principal;
    private final CalculadoraFrete reserva;
    private final Retry retry;
    private final CircuitBreaker circuito;

    public FreteComFallback(CalculadoraFrete principal, CalculadoraFrete reserva, int tentativas, Duration espera,
                            Circuito circuito) {
        this.principal = principal;
        this.reserva = reserva;
        this.retry = Retry.of("melhor-envio", RetryConfig.custom()
                .maxAttempts(tentativas)
                .waitDuration(espera)
                .retryExceptions(ServicoIndisponivelException.class)
                .ignoreExceptions(SemOpcaoDeFreteException.class)
                .build());
        this.circuito = CircuitBreaker.of("melhor-envio", CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(circuito.janela())
                .minimumNumberOfCalls(circuito.janela())
                .failureRateThreshold(50)
                .waitDurationInOpenState(circuito.tempoAberto())
                .permittedNumberOfCallsInHalfOpenState(circuito.chamadasTeste())
                .recordExceptions(ServicoIndisponivelException.class)
                .ignoreExceptions(SemOpcaoDeFreteException.class)
                .build());
        this.circuito.getEventPublisher().onStateTransition(e -> LOG.warn("circuito do Melhor Envio: {} -> {}",
                e.getStateTransition().getFromState(), e.getStateTransition().getToState()));
    }

    @Override
    public List<Frete> cotar(String cep, Dinheiro subtotal, List<Volume> volumes) {
        Supplier<List<Frete>> chamada = CircuitBreaker.decorateSupplier(circuito,
                () -> principal.cotar(cep, subtotal, volumes));
        try {
            return Retry.decorateSupplier(retry, chamada).get();
        } catch (CallNotPermittedException e) {
            LOG.debug("circuito aberto, usando o frete fixo sem chamar a transportadora");
        } catch (ServicoIndisponivelException e) {
            LOG.warn("usando o frete fixo: {}", e.getMessage());
        }
        return reserva.cotar(cep, subtotal, volumes);
    }
}
