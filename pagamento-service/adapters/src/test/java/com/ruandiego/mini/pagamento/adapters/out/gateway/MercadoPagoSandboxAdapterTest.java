package com.ruandiego.mini.pagamento.adapters.out.gateway;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pagamento.application.ServicoIndisponivelException;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;
import com.ruandiego.mini.pagamento.application.port.out.GatewayPagamento;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Mercado Pago falso (JDK HttpServer): confere o que o adapter envia e como ele lê as respostas da API de Orders. */
class MercadoPagoSandboxAdapterTest {

    private static final String QR = ",\"transactions\":{\"payments\":[{\"payment_method\":{\"id\":\"pix\",\"qr_code\":\"000201PIXMP\"}}]}";
    private static final String RECUSA = ",\"transactions\":{\"payments\":[{\"status_detail\":\"rejected_by_issuer\"}]}";

    private HttpServer servidor;
    private final List<String> requisicoes = new CopyOnWriteArrayList<>();
    private final AtomicInteger consultas = new AtomicInteger();
    private volatile int codigoDaCriacao = 201;
    private volatile String criacao = ordem("processed", "");
    private volatile String consulta = ordem("processed", "");
    /** Quantas consultas ainda respondem "processing" antes de a ordem chegar ao estado final. */
    private volatile int consultasEmProcessamento;

    private static String ordem(String status, String resto) {
        return "{\"id\":\"ORD1\",\"status\":\"" + status + "\",\"status_detail\":\"x\"" + resto + "}";
    }

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requisicoes.add(troca.getRequestMethod() + " " + troca.getRequestURI() + " auth="
                    + troca.getRequestHeaders().getFirst("Authorization") + " idempotencia="
                    + troca.getRequestHeaders().getFirst("X-Idempotency-Key") + " " + corpo);
            String caminho = troca.getRequestURI().getPath();
            String resposta;
            int codigo = 200;
            if (caminho.equals("/v1/card_tokens")) {
                resposta = "{\"id\":\"tok_123\"}";
            } else if (caminho.equals("/v1/orders")) {
                codigo = codigoDaCriacao;
                resposta = criacao;
            } else if (caminho.endsWith("/refund")) {
                resposta = ordem("refunded", "");
            } else {
                resposta = consultas.incrementAndGet() <= consultasEmProcessamento ? ordem("processing", "") : consulta;
            }
            byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(codigo, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private MercadoPagoSandboxAdapter adapter() {
        return new MercadoPagoSandboxAdapter("http://127.0.0.1:" + servidor.getAddress().getPort(), "TEST-token",
                "TEST-publica", "comprador@testuser.com", Duration.ofMillis(1));
    }

    private static Dinheiro reais(String valor) {
        return new Dinheiro(new BigDecimal(valor));
    }

    @Test
    void cartaoDeFinalParAprovaComTitularAPRO() {
        GatewayPagamento.ResultadoCartao resultado = adapter().cobrarCartao(reais("100.00"), "4235647728025682", 3, "chave-1");

        assertThat(resultado.aprovado()).isTrue();
        assertThat(resultado.transacaoId()).isEqualTo("ORD1");
        assertThat(requisicoes.get(0)).contains("POST /v1/card_tokens?public_key=TEST-publica").contains("\"APRO\"");
        assertThat(requisicoes.get(1)).startsWith("POST /v1/orders ").contains("auth=Bearer TEST-token")
                .contains("idempotencia=chave-1").contains("\"token\":\"tok_123\"").contains("\"id\":\"visa\"")
                .contains("\"total_amount\":\"100.00\"").contains("\"amount\":\"100.00\"")
                .contains("\"installments\":3");
    }

    @Test
    void cartaoEmProcessamentoEsperaOResultadoDaOrdem() {
        criacao = ordem("processing", "");
        consultasEmProcessamento = 2;

        assertThat(adapter().cobrarCartao(reais("100.00"), "4235647728025682", 1, "chave-1").aprovado()).isTrue();
        assertThat(consultas).hasValue(3);
    }

    @Test
    void cartaoQueNaoSaiDoProcessamentoVira503EmVezDeRecusa() {
        criacao = ordem("processing", "");
        consultasEmProcessamento = Integer.MAX_VALUE;

        assertThatThrownBy(() -> adapter().cobrarCartao(reais("100.00"), "4235647728025682", 1, "chave-1"))
                .isInstanceOf(ServicoIndisponivelException.class).hasMessageContaining("processing");
    }

    @Test
    void cartaoDeFinalImparUsaTitularOTHEEO402ViraRecusa() {
        codigoDaCriacao = 402;
        criacao = "{\"errors\":[{\"code\":\"failed\"}],\"data\":" + ordem("failed", RECUSA) + "}";

        GatewayPagamento.ResultadoCartao resultado = adapter().cobrarCartao(reais("100.00"), "5480832801033311", 1, "chave-1");

        assertThat(resultado.aprovado()).isFalse();
        assertThat(resultado.transacaoId()).isEqualTo("ORD1");
        assertThat(resultado.motivoRecusa()).contains("failed").contains("rejected_by_issuer");
        assertThat(requisicoes.get(0)).contains("\"OTHE\"");
    }

    @Test
    void pixDevolveAOrdemEOCodigoComOPrazoDoPagamento() {
        criacao = ordem("action_required", QR);

        GatewayPagamento.CobrancaPix pix = adapter().gerarPix(reais("50.00"), Instant.now().plusSeconds(1800), "chave-2");

        assertThat(pix.transacaoId()).isEqualTo("ORD1");
        assertThat(pix.codigoCopiaECola()).isEqualTo("000201PIXMP");
        assertThat(requisicoes.get(0)).contains("idempotencia=chave-2").contains("\"id\":\"pix\"")
                .contains("\"type\":\"bank_transfer\"").contains("\"expiration_time\":\"PT30M\"")
                .contains("\"email\":\"comprador@testuser.com\"");
    }

    @Test
    void pixEmProcessamentoEsperaOCodigo() {
        criacao = ordem("processing", "");
        consultasEmProcessamento = 1;
        consulta = ordem("action_required", QR);

        assertThat(adapter().gerarPix(reais("50.00"), Instant.now().plusSeconds(1800), "chave-2").codigoCopiaECola())
                .isEqualTo("000201PIXMP");
    }

    @Test
    void pixSemCodigoVira503() {
        criacao = ordem("processing", "");
        consultasEmProcessamento = Integer.MAX_VALUE;

        assertThatThrownBy(() -> adapter().gerarPix(reais("50.00"), Instant.now().plusSeconds(1800), "chave-2"))
                .isInstanceOf(ServicoIndisponivelException.class).hasMessageContaining("código do Pix");
    }

    @Test
    void estornoChamaORefundDaOrdem() {
        adapter().estornar("ORD1");

        assertThat(requisicoes.get(0)).startsWith("POST /v1/orders/ORD1/refund ").contains("idempotencia=estorno-ORD1");
    }

    @Test
    void consultaTraduzOStatusParaEvento() {
        assertThat(evento("processed")).contains(Evento.APROVADO);
        assertThat(evento("failed")).contains(Evento.RECUSADO);
        assertThat(evento("canceled")).contains(Evento.RECUSADO);
        assertThat(evento("refunded")).contains(Evento.ESTORNADO);
        assertThat(evento("action_required")).isEmpty();
        assertThat(evento("processing")).isEmpty();
    }

    private Optional<Evento> evento(String status) {
        consulta = ordem(status, "");
        return adapter().consultarEvento("ORD1");
    }

    @Test
    void erroDoMercadoPagoVira503NoRest() {
        codigoDaCriacao = 500;

        assertThatThrownBy(() -> adapter().gerarPix(reais("50.00"), Instant.now(), "chave-3"))
                .isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    void mercadoPagoForaDoArVira503NoRest() {
        servidor.stop(0);

        assertThatThrownBy(() -> adapter().estornar("ORD1")).isInstanceOf(ServicoIndisponivelException.class);
    }
}
