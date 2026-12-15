package com.ruandiego.mini.carrinho.adapters.in.web;

import com.ruandiego.mini.carrinho.application.port.in.CalcularDescontoUseCase;
import com.ruandiego.mini.kernel.Dinheiro;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/** Consulta de cupom usada pelo pedido-service ao fechar a compra. 404 = não existe; 422 = não vale para o subtotal. */
@RestController
@Tag(name = "Cupom", description = "Cálculo do desconto de um cupom")
class CupomController {

    record DescontoResposta(String codigo, BigDecimal desconto) {
    }

    private final CalcularDescontoUseCase calcular;

    CupomController(CalcularDescontoUseCase calcular) {
        this.calcular = calcular;
    }

    @GetMapping("/cupons/{codigo}/desconto")
    @Operation(summary = "Quanto o cupom desconta de um subtotal")
    DescontoResposta desconto(@PathVariable String codigo, @RequestParam BigDecimal subtotal) {
        if (subtotal.signum() <= 0) {
            throw new RequisicaoInvalidaException("subtotal deve ser maior que zero");
        }
        CalcularDescontoUseCase.Desconto desconto = calcular.calcular(codigo, new Dinheiro(subtotal));
        return new DescontoResposta(desconto.codigo(), desconto.valor().valor());
    }
}
