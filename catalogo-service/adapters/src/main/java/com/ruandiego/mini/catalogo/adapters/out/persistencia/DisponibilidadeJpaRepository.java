package com.ruandiego.mini.catalogo.adapters.out.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

interface DisponibilidadeJpaRepository extends JpaRepository<DisponibilidadeJpa, String> {

    /**
     * Insere ou atualiza num comando só, e só se o aviso não for mais antigo que o gravado. A ordem das atribuições
     * importa: o MySQL as executa da esquerda para a direita, então `em_estoque` precisa comparar com o `avisado_em`
     * antigo, antes de ele mudar.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query(nativeQuery = true, value = """
            INSERT INTO disponibilidade_produto (produto_id, em_estoque, avisado_em)
            VALUES (:produto, :emEstoque, :avisadoEm) AS novo
            ON DUPLICATE KEY UPDATE
                em_estoque = IF(novo.avisado_em >= disponibilidade_produto.avisado_em,
                                novo.em_estoque, disponibilidade_produto.em_estoque),
                avisado_em = GREATEST(novo.avisado_em, disponibilidade_produto.avisado_em)
            """)
    void registrar(@Param("produto") String produto, @Param("emEstoque") boolean emEstoque,
                   @Param("avisadoEm") Instant avisadoEm);
}
