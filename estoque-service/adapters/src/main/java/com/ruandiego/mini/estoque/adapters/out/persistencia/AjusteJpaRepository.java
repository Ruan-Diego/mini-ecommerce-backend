package com.ruandiego.mini.estoque.adapters.out.persistencia;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface AjusteJpaRepository extends JpaRepository<AjusteJpa, Long> {

    List<AjusteJpa> findByProdutoIdOrderBySeqDesc(String produtoId, Limit limite);
}
