package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.kernel.Dinheiro;

import java.util.Optional;

/**
 * O que vai na caixa de um produto da compra: quantas unidades, quanto vale cada uma (para o seguro) e o tamanho.
 * As medidas podem faltar, porque nem todo produto do catálogo foi medido.
 */
public record Volume(ProdutoId produtoId, int quantidade, Dinheiro valorUnitario, Optional<Medidas> medidas) {
}
