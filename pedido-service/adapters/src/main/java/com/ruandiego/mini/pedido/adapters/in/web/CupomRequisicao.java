package com.ruandiego.mini.pedido.adapters.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** O cupom do carrinho e o desconto que o cliente viu na tela (conferido no carrinho-service). */
record CupomRequisicao(@NotBlank String codigo, @NotNull BigDecimal descontoVisto) {
}
