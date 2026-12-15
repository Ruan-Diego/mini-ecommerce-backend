package com.ruandiego.mini.pedido;

import com.ruandiego.mini.pedido.application.port.out.BrokerMensagens;
import com.ruandiego.mini.pedido.application.port.out.CalculadoraFrete;
import com.ruandiego.mini.pedido.application.port.out.CatalogoConsulta;
import com.ruandiego.mini.pedido.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pedido.application.port.out.CupomConsulta;
import com.ruandiego.mini.pedido.application.port.out.MensagensProcessadas;
import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;
import com.ruandiego.mini.pedido.application.service.EstoqueEventosService;
import com.ruandiego.mini.pedido.application.service.PagamentoEventosService;
import com.ruandiego.mini.pedido.application.port.out.Outbox;
import com.ruandiego.mini.pedido.application.port.out.PedidoRepository;
import com.ruandiego.mini.pedido.application.port.out.PublicadorEventos;
import com.ruandiego.mini.pedido.application.service.AdministracaoPedidosService;
import com.ruandiego.mini.pedido.application.service.PedidoService;
import com.ruandiego.mini.pedido.application.service.RelayDoOutbox;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.interceptor.DefaultTransactionAttribute;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Wiring do pedido: liga os services (que não conhecem Spring) aos adapters.
 *
 * O PedidoService não tem @Transactional, porque a camada application não depende de Spring. A transação
 * entra aqui: o service vira um proxy que abre uma transação por chamada de use case. Assim o pedido e os
 * eventos da outbox são gravados juntos, ou nenhum dos dois (qualquer exceção de runtime desfaz tudo).
 *
 * O relay NÃO é transacional como um todo: ele lê o que já foi commitado, publica no broker e dá baixa
 * mensagem a mensagem (cada baixa é uma transação curta no adapter), sem segurar o banco durante a rede.
 */
@Configuration(proxyBeanMethods = false)
class PedidoConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** Implementa CriarPedido, ConsultarPedidos, CancelarPedido e CotarFrete. */
    @Bean
    PedidoService pedidoService(PedidoRepository pedidos, CalculadoraFrete calculadoraFrete, CatalogoConsulta catalogo,
                                CupomConsulta cupons, NumeradorDePedidos numerador, ChavesDeIdempotencia chaves,
                                PublicadorEventos publicador, Clock relogio, PlatformTransactionManager transacoes) {
        return transacional(new PedidoService(pedidos, calculadoraFrete, catalogo, cupons, numerador, chaves, publicador,
                relogio), transacoes);
    }

    /**
     * Implementa AdministrarPedidos e ConsultarIndicadores (o lado do admin). `loja.fuso` define o que é "hoje"
     * para o painel e as datas do filtro.
     */
    @Bean
    AdministracaoPedidosService administracaoPedidosService(PedidoRepository pedidos, PublicadorEventos publicador,
                                                            Clock relogio, @Value("${loja.fuso:America/Sao_Paulo}") String fuso,
                                                            PlatformTransactionManager transacoes) {
        return transacional(new AdministracaoPedidosService(pedidos, publicador, relogio, ZoneId.of(fuso)), transacoes);
    }

    /** Implementa ProcessarEventoDePagamento: o pedido reagindo ao pagamento aprovado e ao estornado. */
    @Bean
    PagamentoEventosService pagamentoEventosService(PedidoRepository pedidos, MensagensProcessadas processadas,
                                                    PublicadorEventos publicador, Clock relogio,
                                                    PlatformTransactionManager transacoes) {
        return transacional(new PagamentoEventosService(pedidos, processadas, publicador, relogio), transacoes);
    }

    /** Implementa ProcessarEventoDeEstoque: o pedido reagindo ao estoque indisponível (compensação da saga). */
    @Bean
    EstoqueEventosService estoqueEventosService(PedidoRepository pedidos, MensagensProcessadas processadas,
                                                PublicadorEventos publicador, Clock relogio,
                                                PlatformTransactionManager transacoes) {
        return transacional(new EstoqueEventosService(pedidos, processadas, publicador, relogio), transacoes);
    }

    @Bean
    RelayDoOutbox relayDoOutbox(Outbox outbox, BrokerMensagens broker, Clock relogio) {
        return new RelayDoOutbox(outbox, broker, relogio);
    }

    /**
     * Envolve o service num proxy que roda cada método numa transação. O proxy é uma subclasse gerada em
     * tempo de execução: o tipo continua o do service, então ele é injetado por qualquer port de entrada
     * que o service implementa. Exceção de runtime (ex.: TransicaoDeStatusInvalida) desfaz a transação.
     */
    private static <T> T transacional(T service, PlatformTransactionManager transacoes) {
        DefaultTransactionAttribute atributo = new DefaultTransactionAttribute();
        MatchAlwaysTransactionAttributeSource regra = new MatchAlwaysTransactionAttributeSource();
        regra.setTransactionAttribute(atributo);

        ProxyFactory proxy = new ProxyFactory(service);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(transacoes, regra));
        @SuppressWarnings("unchecked")
        T transacional = (T) proxy.getProxy();
        return transacional;
    }
}
