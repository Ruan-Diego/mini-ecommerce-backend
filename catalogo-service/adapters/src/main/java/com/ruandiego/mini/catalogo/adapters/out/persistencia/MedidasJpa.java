package com.ruandiego.mini.catalogo.adapters.out.persistencia;

import com.ruandiego.mini.catalogo.domain.model.Medidas;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** As quatro colunas de medida da tabela produto: todas preenchidas ou todas nulas (há um CHECK no banco). */
@Embeddable
class MedidasJpa {

    @Column(name = "altura_cm")
    private Integer alturaCm;

    @Column(name = "largura_cm")
    private Integer larguraCm;

    @Column(name = "comprimento_cm")
    private Integer comprimentoCm;

    @Column(name = "peso_gramas")
    private Integer pesoGramas;

    protected MedidasJpa() {
        // exigido pelo JPA
    }

    static MedidasJpa de(Medidas medidas) {
        if (medidas == null) {
            return null;
        }
        MedidasJpa linha = new MedidasJpa();
        linha.alturaCm = medidas.alturaCm();
        linha.larguraCm = medidas.larguraCm();
        linha.comprimentoCm = medidas.comprimentoCm();
        linha.pesoGramas = medidas.pesoGramas();
        return linha;
    }

    Medidas paraDominio() {
        return new Medidas(alturaCm, larguraCm, comprimentoCm, pesoGramas);
    }
}
