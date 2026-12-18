package com.ruandiego.mini.pedido.adapters.in.web;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.port.in.CotarFreteUseCase;
import com.ruandiego.mini.pedido.domain.model.ProdutoId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cotação de frete: `GET /fretes/cotacao?cep=01310100&subtotal=250.00&itens=<produtoId>:2,<produtoId>:1`. `itens` é
 * opcional; sem ele, quem cota por tamanho usa um pacote padrão.
 */
@RestController
class FreteController {

    private final CotarFreteUseCase cotar;

    FreteController(CotarFreteUseCase cotar) {
        this.cotar = cotar;
    }

    @GetMapping("/fretes/cotacao")
    List<FreteResposta> cotacao(@RequestParam String cep, @RequestParam BigDecimal subtotal,
                                @RequestParam(defaultValue = "") List<String> itens) {
        if (subtotal.signum() < 0) {
            throw new RequisicaoInvalidaException("o subtotal não pode ser negativo");
        }
        return cotar.cotar(cep, new Dinheiro(subtotal), itens.stream().map(FreteController::item).toList()).stream().map(FreteResposta::de).toList();
    }

    private static CotarFreteUseCase.Item item(String texto) {
        String[] partes = texto.split(":");
        try {
            if (partes.length == 2) {
                return new CotarFreteUseCase.Item(ProdutoId.de(partes[0]), Integer.parseInt(partes[1]));
            }
        } catch (IllegalArgumentException e) {
            // cai no erro abaixo: id que não é UUID ou quantidade que não é número
        }
        throw new RequisicaoInvalidaException("item inválido: " + texto + " (use <produtoId>:<quantidade>)");
    }
}
