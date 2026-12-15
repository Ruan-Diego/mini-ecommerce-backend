package com.ruandiego.mini.pedido.adapters.out.persistencia;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruandiego.mini.pedido.application.contrato.PedidoRepositoryContrato;
import com.ruandiego.mini.pedido.application.port.out.PedidoRepository;
import com.ruandiego.mini.pedido.domain.model.MudancaDeStatus;
import com.ruandiego.mini.pedido.domain.model.Pedido;
import com.ruandiego.mini.pedido.domain.model.PedidoId;
import com.ruandiego.mini.pedido.domain.model.StatusPedido;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import javax.sql.DataSource;

/**
 * O adapter JPA passa nos mesmos cenários do adapter em memória, contra um MySQL de verdade (Flyway cria
 * o schema e o Hibernate valida as entidades contra ele). Sem transação de teste: o @Transactional do
 * @DataJpaTest não vale para métodos herdados do contrato, então cada teste limpa as tabelas.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MySqlDeTeste.class, PedidoRepositoryJpa.class, NumeradorDePedidosJpa.class})
class PedidoRepositoryJpaTest extends PedidoRepositoryContrato {

    @Autowired
    private PedidoRepositoryJpa pedidos;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private NumeradorDePedidosJpa numerador;

    @BeforeEach
    @AfterEach
    void limpar() {
        MySqlDeTeste.limpar(jdbc);
    }

    @Override
    protected PedidoRepository pedidos() {
        return pedidos;
    }

    /** A V7 encontra pedidos já gravados: volta o schema para a V6, grava dois pedidos e migra de novo. */
    @Test
    void migracaoNumeraOsPedidosAntigosPorDataEMontaOHistorico() {
        DataSource banco = jdbc.getDataSource();
        Flyway.configure().dataSource(banco).cleanDisabled(false).load().clean();
        Flyway.configure().dataSource(banco).target("6").load().migrate();
        inserirPedidoDaV6("22222222-2222-4222-8222-222222222222", "PAGO", "2026-11-21 10:00:00", "2026-11-21 10:05:00");
        inserirPedidoDaV6("11111111-1111-4111-8111-111111111111", "AGUARDANDO_PAGAMENTO", "2026-11-20 10:00:00",
                "2026-11-20 10:00:00");

        Flyway.configure().dataSource(banco).load().migrate();

        Pedido antigo = pedidos.buscarPorId(PedidoId.de("11111111-1111-4111-8111-111111111111")).orElseThrow();
        Pedido pago = pedidos.buscarPorId(PedidoId.de("22222222-2222-4222-8222-222222222222")).orElseThrow();
        assertThat(antigo.numero()).isEqualTo(10_001);
        assertThat(pago.numero()).isEqualTo(10_002);
        assertThat(antigo.historico()).extracting(m -> m.status()).containsExactly(StatusPedido.AGUARDANDO_PAGAMENTO);
        assertThat(pago.historico()).containsExactly(
                new MudancaDeStatus(StatusPedido.AGUARDANDO_PAGAMENTO, pago.criadoEm()),
                new MudancaDeStatus(StatusPedido.PAGO, pago.atualizadoEm()));
        assertThat(numerador.proximo()).isEqualTo(10_003);
    }

    private void inserirPedidoDaV6(String id, String status, String criadoEm, String atualizadoEm) {
        jdbc.update("""
                INSERT INTO pedido (id, cliente_id, status, frete_codigo, frete_nome, frete_valor, frete_prazo_dias,
                    desconto, end_destinatario, end_cep, end_logradouro, end_numero, end_bairro, end_cidade, end_uf,
                    criado_em, atualizado_em, versao)
                VALUES (?, 'ana', ?, 'padrao', 'Padrão', 10, 5, 0, 'Ana', '01310100', 'Av. Paulista', '1000',
                    'Bela Vista', 'São Paulo', 'SP', ?, ?, 0)""", id, status, criadoEm, atualizadoEm);
        jdbc.update("""
                INSERT INTO item_pedido (pedido_id, posicao, produto_id, nome, preco_unitario, quantidade)
                VALUES (?, 0, ?, 'Esfera', 100, 1)""", id, id);
    }
}
