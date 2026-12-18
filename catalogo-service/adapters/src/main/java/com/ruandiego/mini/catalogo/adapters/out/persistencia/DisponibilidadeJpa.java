package com.ruandiego.mini.catalogo.adapters.out.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Linha de disponibilidade_produto. Só para a leitura (o filtro da busca); a gravação é um comando SQL único no
 * {@link DisponibilidadeJpaRepository}, para dois avisos simultâneos não se atropelarem.
 */
@Entity
@Table(name = "disponibilidade_produto")
class DisponibilidadeJpa {

    @Id
    @Column(name = "produto_id", columnDefinition = "char(36)")
    private String produtoId;

    @Column(name = "em_estoque", nullable = false)
    private boolean emEstoque;

    @Column(name = "avisado_em", nullable = false, columnDefinition = "datetime(6)")
    private Instant avisadoEm;

    protected DisponibilidadeJpa() {
        // exigido pelo JPA
    }

    boolean isEmEstoque() {
        return emEstoque;
    }
}
