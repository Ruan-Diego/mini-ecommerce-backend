package com.ruandiego.mini.pagamento.application.contrato;

import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia.Registro;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Contrato do port ChavesDeIdempotencia. Quem estende devolve um registro vazio a cada teste. */
public abstract class ChavesDeIdempotenciaContrato {

    private static final ClienteId ANA = new ClienteId("ana");
    private static final String IMPRESSAO = "a".repeat(64);

    protected abstract ChavesDeIdempotencia chaves();

    @Test
    void chaveNovaFicaComORecursoEARepeticaoDevolveOMesmo() {
        UUID primeiro = UUID.randomUUID();

        assertThat(chaves().reservar(ANA, "chave-1", primeiro, IMPRESSAO)).isEqualTo(new Registro(primeiro, IMPRESSAO));
        assertThat(chaves().reservar(ANA, "chave-1", UUID.randomUUID(), "b".repeat(64)))
                .isEqualTo(new Registro(primeiro, IMPRESSAO));
    }

    @Test
    void aChaveValePorCliente() {
        UUID daAna = UUID.randomUUID();
        UUID doBeto = UUID.randomUUID();

        chaves().reservar(ANA, "chave-1", daAna, IMPRESSAO);

        assertThat(chaves().reservar(new ClienteId("beto"), "chave-1", doBeto, IMPRESSAO).recurso()).isEqualTo(doBeto);
    }

    @Test
    void chavesQueSoMudamNaCaixaSaoDiferentes() {
        UUID minuscula = UUID.randomUUID();
        UUID maiuscula = UUID.randomUUID();

        chaves().reservar(ANA, "abc", minuscula, IMPRESSAO);

        assertThat(chaves().reservar(ANA, "ABC", maiuscula, IMPRESSAO).recurso()).isEqualTo(maiuscula);
    }
}
