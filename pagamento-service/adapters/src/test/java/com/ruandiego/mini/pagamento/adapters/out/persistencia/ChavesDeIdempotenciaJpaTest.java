package com.ruandiego.mini.pagamento.adapters.out.persistencia;

import com.ruandiego.mini.pagamento.application.contrato.ChavesDeIdempotenciaContrato;
import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** O adapter real (MySQL) cumpre o contrato. A corrida entre requisições iguais é provada no teste de integração. */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MySqlDeTeste.class, ChavesDeIdempotenciaJpa.class})
class ChavesDeIdempotenciaJpaTest extends ChavesDeIdempotenciaContrato {

    @Autowired
    private ChavesDeIdempotenciaJpa chaves;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void limpar() {
        MySqlDeTeste.limpar(jdbc);
    }

    @Override
    protected ChavesDeIdempotencia chaves() {
        return chaves;
    }
}
