package com.ruandiego.mini.catalogo.domain.model;

import com.ruandiego.mini.catalogo.domain.RegraDeNegocioException;

/**
 * O tamanho e o peso do produto já embalado, para calcular o frete. Centímetros e gramas inteiros: é a precisão que
 * as transportadoras usam, e inteiro não tem erro de arredondamento.
 */
public record Medidas(int alturaCm, int larguraCm, int comprimentoCm, int pesoGramas) {

    public static final int LADO_MAXIMO_CM = 200;
    public static final int PESO_MAXIMO_GRAMAS = 100_000;

    public Medidas {
        validar("altura", alturaCm, LADO_MAXIMO_CM, "cm");
        validar("largura", larguraCm, LADO_MAXIMO_CM, "cm");
        validar("comprimento", comprimentoCm, LADO_MAXIMO_CM, "cm");
        validar("peso", pesoGramas, PESO_MAXIMO_GRAMAS, "g");
    }

    private static void validar(String nome, int valor, int maximo, String unidade) {
        if (valor < 1 || valor > maximo) {
            throw new RegraDeNegocioException("medidas", nome + " deve ser de 1 a " + maximo + " " + unidade);
        }
    }
}
