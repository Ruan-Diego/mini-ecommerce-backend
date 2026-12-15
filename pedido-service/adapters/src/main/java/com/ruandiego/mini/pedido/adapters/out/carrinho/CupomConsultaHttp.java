package com.ruandiego.mini.pedido.adapters.out.carrinho;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.ServicoIndisponivelException;
import com.ruandiego.mini.pedido.application.port.out.CupomConsulta;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

/**
 * Adapter real do port CupomConsulta: chama o carrinho-service (`GET /cupons/{codigo}/desconto?subtotal=`).
 *
 * 404 (não existe) e 422 (vencido ou abaixo do mínimo) são respostas normais: o cupom não vale, Optional vazio.
 * Qualquer outra falha vira ServicoIndisponivelException (503): melhor não criar o pedido do que cobrar sem o
 * desconto que o cliente viu.
 */
@Component
public class CupomConsultaHttp implements CupomConsulta {

    private final RestClient http;

    public CupomConsultaHttp(@Value("${pedido.carrinho.url:http://localhost:8082}") String urlBase) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout((int) Duration.ofSeconds(2).toMillis());
        fabrica.setReadTimeout((int) Duration.ofSeconds(3).toMillis());
        this.http = RestClient.builder().baseUrl(urlBase).requestFactory(fabrica).build();
    }

    @Override
    public Optional<Dinheiro> desconto(String codigo, Dinheiro subtotal) {
        try {
            DescontoJson resposta = http.get()
                    .uri("/cupons/{codigo}/desconto?subtotal={subtotal}", codigo, subtotal.valor().toPlainString())
                    .retrieve().body(DescontoJson.class);
            if (resposta == null || resposta.desconto() == null) {
                throw new ServicoIndisponivelException("carrinho respondeu sem o desconto", null);
            }
            return Optional.of(new Dinheiro(resposta.desconto()));
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND || e.getStatusCode() == HttpStatus.UNPROCESSABLE_ENTITY) {
                return Optional.empty();
            }
            throw new ServicoIndisponivelException("carrinho recusou a consulta do cupom: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException("carrinho indisponível", e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DescontoJson(BigDecimal desconto) {
    }
}
