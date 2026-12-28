package com.ruandiego.mini.pagamento.adapters.out.gateway;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pagamento.application.ServicoIndisponivelException;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;
import com.ruandiego.mini.pagamento.application.port.out.GatewayPagamento;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Adapter do port GatewayPagamento para o sandbox do Mercado Pago, pela API de Orders. Só existe com
 * `pagamento.gateway=mercadopago`; com `fake` (o padrão) quem vale é o GatewayFakeAdapter. O domínio e a application não
 * sabem qual está ligado. A transação do nosso domínio é a ordem (`ORD...`), que tem um pagamento só.
 *
 * <b>Resposta assíncrona:</b> `POST /v1/orders` pode responder `processing`, sem resultado nem QR code. O port é síncrono,
 * então o adapter consulta a ordem por alguns segundos. Se ela não sair disso, lança ServicoIndisponivelException e
 * nada é gravado: a repetição com a mesma chave devolve a mesma ordem, sem cobrar de novo.
 *
 * O resultado do Pix chega depois, pelo webhook ({@link com.ruandiego.mini.pagamento.adapters.in.web.MercadoPagoWebhookController})
 * ou pela consulta periódica. No sandbox o pagador de nome "APRO" faz o Pix ser pago sozinho.
 *
 * <b>Limite do sandbox (cartão):</b> a API só aceita um token de cartão, e o token normal nasce no navegador (MP.js),
 * para o número nunca passar pelo servidor. O port atual recebe o número, então este adapter gera o token no servidor
 * com os dados de teste (validade e CVV fixos) e escolhe o resultado pelo nome do titular: "APRO" aprova e "OTHE"
 * recusa. Mantemos a regra do fake: último dígito par aprova, ímpar recusa. Para produção o port deve passar a receber
 * o token do navegador; não use este adapter com cartões reais.
 *
 * Falha de rede, timeout ou 5xx viram ServicoIndisponivelException (503 no REST); nada é gravado nesse caso.
 */
@Component
@ConditionalOnProperty(name = "pagamento.gateway", havingValue = "mercadopago")
public class MercadoPagoSandboxAdapter implements GatewayPagamento {

    private static final int CONSULTAS = 6;

    private final RestClient http;
    private final String chavePublica;
    private final String emailPagador;
    private final Duration esperaEntreConsultas;

    @Autowired
    public MercadoPagoSandboxAdapter(
            @Value("${pagamento.mercadopago.url:https://api.mercadopago.com}") String urlBase,
            @Value("${pagamento.mercadopago.access-token}") String tokenDeAcesso,
            @Value("${pagamento.mercadopago.public-key}") String chavePublica,
            @Value("${pagamento.mercadopago.email-pagador:test_user@testuser.com}") String emailPagador) {
        this(urlBase, tokenDeAcesso, chavePublica, emailPagador, Duration.ofSeconds(1));
    }

    MercadoPagoSandboxAdapter(String urlBase, String tokenDeAcesso, String chavePublica, String emailPagador,
                              Duration esperaEntreConsultas) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        fabrica.setReadTimeout((int) Duration.ofSeconds(10).toMillis());
        this.http = RestClient.builder().baseUrl(urlBase).requestFactory(fabrica)
                .defaultHeader("Authorization", "Bearer " + tokenDeAcesso)
                .build();
        this.chavePublica = chavePublica;
        this.emailPagador = emailPagador;
        this.esperaEntreConsultas = esperaEntreConsultas;
    }

    @Override
    public ResultadoCartao cobrarCartao(Dinheiro valor, String numeroCartao, int parcelas, String chave) {
        try {
            int ultimoDigito = numeroCartao.charAt(numeroCartao.length() - 1) - '0';
            String titular = ultimoDigito % 2 == 0 ? "APRO" : "OTHE";
            Map<String, Object> pagamento = Map.of(
                    "amount", emTexto(valor),
                    "payment_method", Map.of(
                            "id", numeroCartao.startsWith("4") ? "visa" : "master",
                            "type", "credit_card",
                            "token", gerarToken(numeroCartao, titular),
                            "installments", parcelas));
            OrdemMp ordem = esperar(criarOrdem(valor, pagamento, chave), o -> !o.emProcessamento());
            Optional<Evento> evento = eventoDoStatus(ordem.status());
            if (evento.isEmpty()) {
                // Nem aprovada nem recusada: dizer "recusado" deixaria uma cobrança que ainda pode ser aprovada.
                throw new ServicoIndisponivelException("Mercado Pago ainda não decidiu a cobrança ("
                        + ordem.status() + "): tente de novo", null);
            }
            return evento.get() == Evento.APROVADO
                    ? new ResultadoCartao(ordem.id(), true, null)
                    : new ResultadoCartao(ordem.id(), false, "cartão não aprovado pela operadora (" + ordem.motivo() + ")");
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Mercado Pago indisponível ou recusou a cobrança", e);
        }
    }

    @Override
    public CobrancaPix gerarPix(Dinheiro valor, Instant expiraEm, String chave) {
        try {
            // Arredonda para cima: o nosso prazo (30 min) já perdeu alguns milissegundos até aqui.
            long minutos = Math.max(1, Duration.between(Instant.now(), expiraEm).plusSeconds(59).toMinutes());
            Map<String, Object> pagamento = Map.of(
                    "amount", emTexto(valor),
                    "expiration_time", "PT" + minutos + "M",
                    "payment_method", Map.of("id", "pix", "type", "bank_transfer"));
            OrdemMp ordem = esperar(criarOrdem(valor, pagamento, chave), o -> !o.emProcessamento() || o.qrCode() != null);
            if (ordem.qrCode() == null || ordem.qrCode().isBlank()) {
                throw new ServicoIndisponivelException("Mercado Pago não devolveu o código do Pix (ordem "
                        + ordem.status() + "): tente de novo", null);
            }
            return new CobrancaPix(ordem.id(), ordem.qrCode());
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Mercado Pago indisponível ou recusou o Pix", e);
        }
    }

    @Override
    public void estornar(String transacaoId) {
        try {
            http.post().uri("/v1/orders/{id}/refund", transacaoId)
                    // Estorna-se o valor todo, uma vez: repetir o pedido de estorno não devolve o dinheiro de novo.
                    .header("X-Idempotency-Key", "estorno-" + transacaoId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Mercado Pago recusou ou não recebeu o estorno", e);
        }
    }

    /**
     * O webhook só avisa "algo mudou na ordem X"; quem diz o que mudou é esta consulta, feita com o nosso token,
     * e não o corpo da notificação.
     */
    @Override
    public Optional<Evento> consultarEvento(String transacaoId) {
        try {
            return eventoDoStatus(consultar(transacaoId).status());
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("Mercado Pago indisponível na consulta do pagamento", e);
        }
    }

    static Optional<Evento> eventoDoStatus(String status) {
        if (status == null) {
            return Optional.empty();
        }
        return switch (status) {
            case "processed" -> Optional.of(Evento.APROVADO);
            case "failed", "canceled", "expired" -> Optional.of(Evento.RECUSADO);
            case "refunded", "charged_back" -> Optional.of(Evento.ESTORNADO);
            default -> Optional.empty();
        };
    }

    private OrdemMp criarOrdem(Dinheiro valor, Map<String, Object> pagamento, String chave) {
        try {
            return exigirCorpo(http.post().uri("/v1/orders")
                    .header("X-Idempotency-Key", chave)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "type", "online",
                            "processing_mode", "automatic",
                            "external_reference", chave,
                            "total_amount", emTexto(valor),
                            "payer", Map.of("email", emailPagador, "first_name", "APRO"),
                            "transactions", Map.of("payments", List.of(pagamento))))
                    .retrieve().body(OrdemMp.class));
        } catch (HttpClientErrorException e) {
            // 402: a ordem foi criada, mas o pagamento falhou (cartão recusado). A ordem vem em "data".
            if (e.getStatusCode().value() != 402) {
                throw e;
            }
            FalhaMp falha = e.getResponseBodyAs(FalhaMp.class);
            return exigirCorpo(falha == null ? null : falha.data());
        }
    }

    private OrdemMp esperar(OrdemMp ordem, Predicate<OrdemMp> pronta) {
        OrdemMp atual = ordem;
        for (int i = 0; i < CONSULTAS && !pronta.test(atual); i++) {
            try {
                Thread.sleep(esperaEntreConsultas);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServicoIndisponivelException("espera pelo Mercado Pago interrompida", e);
            }
            atual = consultar(atual.id());
        }
        return atual;
    }

    private OrdemMp consultar(String id) {
        return exigirCorpo(http.get().uri("/v1/orders/{id}", id).retrieve().body(OrdemMp.class));
    }

    private String gerarToken(String numeroCartao, String titular) {
        TokenMp token = http.post().uri(uri -> uri.path("/v1/card_tokens").queryParam("public_key", chavePublica).build())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "card_number", numeroCartao,
                        "security_code", "123",
                        "expiration_month", 11,
                        "expiration_year", 2030,
                        "cardholder", Map.of("name", titular, "identification",
                                Map.of("type", "CPF", "number", "12345678909"))))
                .retrieve().body(TokenMp.class);
        if (token == null || token.id() == null) {
            throw new ServicoIndisponivelException("Mercado Pago não devolveu o token do cartão", null);
        }
        return token.id();
    }

    /** A API de Orders recebe os valores como texto, com duas casas. */
    private static String emTexto(Dinheiro valor) {
        return valor.valor().setScale(2).toPlainString();
    }

    private static OrdemMp exigirCorpo(OrdemMp ordem) {
        if (ordem == null || ordem.id() == null) {
            throw new ServicoIndisponivelException("Mercado Pago respondeu sem a ordem", null);
        }
        return ordem;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenMp(String id) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record FalhaMp(OrdemMp data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OrdemMp(String id, String status, @JsonProperty("status_detail") String statusDetail, Transacoes transactions) {

        boolean emProcessamento() {
            return "processing".equals(status) || "created".equals(status);
        }

        private Optional<Pagamento> pagamento() {
            return transactions == null || transactions.payments() == null
                    ? Optional.empty() : transactions.payments().stream().findFirst();
        }

        String qrCode() {
            return pagamento().map(Pagamento::paymentMethod).map(Meio::qrCode).orElse(null);
        }

        String motivo() {
            return status + ": " + pagamento().map(Pagamento::statusDetail).orElse(statusDetail);
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Transacoes(List<Pagamento> payments) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Pagamento(@JsonProperty("status_detail") String statusDetail,
                         @JsonProperty("payment_method") Meio paymentMethod) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        record Meio(@JsonProperty("qr_code") String qrCode) {
        }
    }
}
