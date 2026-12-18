package com.ruandiego.mini.pagamento.adapters.out.persistencia;

import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Adapter real das chaves de idempotência. O `INSERT IGNORE` decide quem chegou primeiro pela chave primária
 * (cliente, chave) e faz a requisição repetida esperar a transação da primeira. O `FOR SHARE` lê a linha já
 * confirmada por ela, e não a foto do início desta transação.
 */
@Component
class ChavesDeIdempotenciaJpa implements ChavesDeIdempotencia {

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional
    public Registro reservar(ClienteId cliente, String chave, UUID recurso, String impressao) {
        int linhas = em.createNativeQuery("""
                        INSERT IGNORE INTO chave_idempotencia (cliente_id, chave, recurso_id, impressao, criada_em)
                        VALUES (?1, ?2, ?3, ?4, ?5)""")
                .setParameter(1, cliente.valor())
                .setParameter(2, chave)
                .setParameter(3, recurso.toString())
                .setParameter(4, impressao)
                .setParameter(5, Instant.now())
                .executeUpdate();
        if (linhas > 0) {
            return new Registro(recurso, impressao);
        }
        Object[] dono = (Object[]) em.createNativeQuery("""
                        SELECT recurso_id, impressao FROM chave_idempotencia
                        WHERE cliente_id = ?1 AND chave = ?2 FOR SHARE""")
                .setParameter(1, cliente.valor())
                .setParameter(2, chave)
                .getSingleResult();
        return new Registro(UUID.fromString(dono[0].toString()), dono[1].toString());
    }
}
