package com.ruandiego.mini.catalogo.domain.model;

import com.ruandiego.mini.catalogo.domain.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MedidasTest {

    @Test
    void aceitaOsLimites() {
        assertThat(new Medidas(1, 1, 1, 1).pesoGramas()).isEqualTo(1);
        assertThat(new Medidas(200, 200, 200, 100_000).alturaCm()).isEqualTo(200);
    }

    @Test
    void recusaForaDosLimitesDizendoQualEOCampoDoFormulario() {
        assertThatThrownBy(() -> new Medidas(0, 10, 10, 500)).hasMessageContaining("altura");
        assertThatThrownBy(() -> new Medidas(10, 201, 10, 500)).hasMessageContaining("largura");
        assertThatThrownBy(() -> new Medidas(10, 10, -1, 500)).hasMessageContaining("comprimento");
        assertThatThrownBy(() -> new Medidas(10, 10, 10, 100_001)).hasMessageContaining("peso")
                .isInstanceOfSatisfying(RegraDeNegocioException.class, e -> assertThat(e.campo()).isEqualTo("medidas"));
    }
}
