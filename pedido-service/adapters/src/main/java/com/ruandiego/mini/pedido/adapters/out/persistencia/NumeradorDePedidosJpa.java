package com.ruandiego.mini.pedido.adapters.out.persistencia;

import com.ruandiego.mini.pedido.application.port.out.NumeradorDePedidos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter real do numerador: uma tabela só com AUTO_INCREMENT. O MySQL dá o número sem segurar lock até o fim da
 * transação, então dois pedidos simultâneos não esperam um pelo outro (o preço é poder haver buracos).
 */
@Component
class NumeradorDePedidosJpa implements NumeradorDePedidos {

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional // as duas consultas precisam da mesma conexão: LAST_INSERT_ID é por conexão
    public long proximo() {
        em.createNativeQuery("INSERT INTO numeracao_pedido () VALUES ()").executeUpdate();
        return ((Number) em.createNativeQuery("SELECT LAST_INSERT_ID()").getSingleResult()).longValue();
    }
}
