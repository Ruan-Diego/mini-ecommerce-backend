package com.ruandiego.mini.pagamento.adapters.in.web;

import com.ruandiego.mini.pagamento.adapters.out.gateway.MercadoPagoSandboxAdapter;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

/**
 * Webhook do Mercado Pago, no mesmo caminho do webhook do fake (`/webhooks/gateway`): só um dos dois existe,
 * conforme `pagamento.gateway`. O formato é o do Mercado Pago, que traduzimos para o evento do nosso domínio.
 *
 * Autenticação: o Mercado Pago assina a notificação (cabeçalho `x-signature` = `ts=...,v1=...`), com HMAC-SHA256 de
 * `id:<data.id>;request-id:<x-request-id>;ts:<ts>;` (id em minúsculas; sem o request-id se ele
 * não vier), usando o segredo do webhook (`pagamento.mercadopago.webhook-secret`).
 * Sem assinatura válida, 401. Mesmo com ela, o corpo não é confiado: o estado vem de uma consulta ao Mercado Pago
 * (`consultarEvento`). Pagamento ainda pendente responde 200 e é ignorado.
 */
@RestController
@ConditionalOnProperty(name = "pagamento.gateway", havingValue = "mercadopago")
class MercadoPagoWebhookController {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoWebhookController.class);

    private final ProcessarEventoDoGatewayUseCase processar;
    private final MercadoPagoSandboxAdapter mercadoPago;
    private final byte[] segredo;

    MercadoPagoWebhookController(ProcessarEventoDoGatewayUseCase processar, MercadoPagoSandboxAdapter mercadoPago,
                                 @Value("${pagamento.mercadopago.webhook-secret}") String segredo) {
        if (segredo.isBlank()) {
            log.warn("sem pagamento.mercadopago.webhook-secret: toda notificação do Mercado Pago será recusada (401)");
        }
        this.processar = processar;
        this.mercadoPago = mercadoPago;
        this.segredo = segredo.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/webhooks/gateway")
    Map<String, String> receber(@RequestParam(value = "data.id", required = false) String idDaOrdem,
                                @RequestParam(value = "type", required = false) String tipo,
                                @RequestHeader(value = "x-signature", required = false) String assinatura,
                                @RequestHeader(value = "x-request-id", required = false) String idDaRequisicao) {
        if (!assinaturaValida(assinatura, idDaOrdem, idDaRequisicao)) {
            throw new NaoAutenticadoException();
        }
        if (!"order".equals(tipo)) {
            return Map.of("resultado", "IGNORADO");
        }
        Optional<Evento> evento = mercadoPago.consultarEvento(idDaOrdem);
        if (evento.isEmpty()) {
            return Map.of("resultado", "IGNORADO");
        }
        return Map.of("resultado", processar.processar(idDaOrdem, evento.get()).name());
    }

    private boolean assinaturaValida(String assinatura, String idDaOrdem, String idDaRequisicao) {
        if (segredo.length == 0 || assinatura == null || idDaOrdem == null) {
            return false;
        }
        String ts = null;
        String v1 = null;
        for (String parte : assinatura.split(",")) {
            String[] par = parte.trim().split("=", 2);
            if (par.length == 2 && par[0].equals("ts")) {
                ts = par[1];
            } else if (par.length == 2 && par[0].equals("v1")) {
                v1 = par[1];
            }
        }
        if (ts == null || v1 == null) {
            return false;
        }
        String manifesto = "id:" + idDaOrdem.toLowerCase() + ";"
                + (idDaRequisicao == null ? "" : "request-id:" + idDaRequisicao + ";") + "ts:" + ts + ";";
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo, "HmacSHA256"));
            String esperado = HexFormat.of().formatHex(mac.doFinal(manifesto.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), v1.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
