package com.ruandiego.mini.pedido.domain.model;

/** Tamanho e peso de um produto embalado, como o catálogo informa. Quem valida é o catálogo, o dono do dado. */
public record Medidas(int alturaCm, int larguraCm, int comprimentoCm, int pesoGramas) {
}
