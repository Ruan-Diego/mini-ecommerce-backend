package com.ruandiego.mini.pedido.adapters.out.carrinho;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.ServicoIndisponivelException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** O adapter HTTP contra um carrinho falso do JDK: prova a URL chamada, o cupom que não vale e a falha de rede. */
class CupomConsultaHttpTest {

    private static HttpServer carrinhoFalso;

    @BeforeAll
    static void subir() throws IOException {
        carrinhoFalso = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        carrinhoFalso.createContext("/cupons/", troca -> {
            String pedido = troca.getRequestURI().getPath() + "?" + troca.getRequestURI().getQuery();
            int status = switch (pedido) {
                case "/cupons/BEMVINDO/desconto?subtotal=200.00" -> 200;
                case "/cupons/VENCIDO/desconto?subtotal=200.00" -> 422;
                case "/cupons/QUEBRADO/desconto?subtotal=200.00" -> 500;
                default -> 404;
            };
            byte[] bytes = (status == 200 ? "{\"codigo\":\"BEMVINDO\",\"desconto\":20.0,\"novo\":1}" : "{}")
                    .getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
        carrinhoFalso.start();
    }

    @AfterAll
    static void parar() {
        carrinhoFalso.stop(0);
    }

    private static CupomConsultaHttp adapter() {
        return new CupomConsultaHttp("http://localhost:" + carrinhoFalso.getAddress().getPort());
    }

    @Test
    void leODescontoDoSubtotal() {
        assertThat(adapter().desconto("BEMVINDO", Dinheiro.de("200"))).contains(Dinheiro.de("20.00"));
    }

    @Test
    void cupomInexistenteOuQueNaoValeViraOptionalVazio() {
        assertThat(adapter().desconto("NAOEXISTE", Dinheiro.de("200"))).isEmpty();
        assertThat(adapter().desconto("VENCIDO", Dinheiro.de("200"))).isEmpty();
    }

    @Test
    void erroOuCarrinhoForaDoArViraServicoIndisponivel() {
        assertThatThrownBy(() -> adapter().desconto("QUEBRADO", Dinheiro.de("200")))
                .isInstanceOf(ServicoIndisponivelException.class);
        assertThatThrownBy(() -> new CupomConsultaHttp("http://localhost:1").desconto("BEMVINDO", Dinheiro.de("200")))
                .isInstanceOf(ServicoIndisponivelException.class);
    }
}
