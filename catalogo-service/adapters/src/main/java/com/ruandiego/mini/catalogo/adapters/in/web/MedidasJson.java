package com.ruandiego.mini.catalogo.adapters.in.web;

import com.ruandiego.mini.catalogo.domain.model.Medidas;
import jakarta.validation.constraints.NotNull;

/** Medidas do produto embalado no JSON, na entrada e na saída. Na entrada, ou vêm as quatro ou nenhuma. */
record MedidasJson(@NotNull(message = "informe a altura") Integer alturaCm,
                   @NotNull(message = "informe a largura") Integer larguraCm,
                   @NotNull(message = "informe o comprimento") Integer comprimentoCm,
                   @NotNull(message = "informe o peso") Integer pesoGramas) {

    static MedidasJson de(Medidas m) {
        return new MedidasJson(m.alturaCm(), m.larguraCm(), m.comprimentoCm(), m.pesoGramas());
    }

    Medidas paraDominio() {
        return new Medidas(alturaCm, larguraCm, comprimentoCm, pesoGramas);
    }
}
