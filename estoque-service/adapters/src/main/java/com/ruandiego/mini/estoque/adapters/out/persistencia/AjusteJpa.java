package com.ruandiego.mini.estoque.adapters.out.persistencia;

import com.ruandiego.mini.estoque.domain.model.Ajuste;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;
import com.ruandiego.mini.estoque.domain.model.TipoDeAjuste;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

/** Linha de ajuste_estoque. `seq` é só a ordem de gravação; o domínio não a conhece. */
@Entity
@Immutable
@Table(name = "ajuste_estoque")
class AjusteJpa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long seq;

    @Column(name = "produto_id", columnDefinition = "char(36)", nullable = false)
    private String produtoId;

    @Column(nullable = false, length = 10)
    private String tipo;

    @Column(nullable = false)
    private int quantidade;

    @Column(name = "disponivel_antes", nullable = false)
    private int disponivelAntes;

    @Column(name = "disponivel_depois", nullable = false)
    private int disponivelDepois;

    @Column(name = "ajustado_em", nullable = false, columnDefinition = "datetime(6)")
    private Instant ajustadoEm;

    protected AjusteJpa() {
        // exigido pelo JPA
    }

    static AjusteJpa de(Ajuste ajuste) {
        AjusteJpa linha = new AjusteJpa();
        linha.produtoId = ajuste.produtoId().toString();
        linha.tipo = ajuste.tipo().name();
        linha.quantidade = ajuste.quantidade();
        linha.disponivelAntes = ajuste.disponivelAntes();
        linha.disponivelDepois = ajuste.disponivelDepois();
        linha.ajustadoEm = ajuste.em();
        return linha;
    }

    Ajuste paraDominio() {
        return new Ajuste(ProdutoId.de(produtoId), TipoDeAjuste.valueOf(tipo), quantidade, disponivelAntes,
                disponivelDepois, ajustadoEm);
    }
}
