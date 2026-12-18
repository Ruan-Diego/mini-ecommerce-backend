package com.ruandiego.mini.estoque.application.contrato;

import com.ruandiego.mini.estoque.application.port.out.HistoricoDeAjustes;
import com.ruandiego.mini.estoque.domain.model.Ajuste;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;
import com.ruandiego.mini.estoque.domain.model.TipoDeAjuste;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Contrato do port HistoricoDeAjustes. Quem estende devolve um histórico vazio a cada teste. */
public abstract class HistoricoDeAjustesContrato {

    private static final Instant AGORA = Instant.parse("2026-12-15T12:00:00Z");

    protected abstract HistoricoDeAjustes historico();

    private static ProdutoId produto() {
        return new ProdutoId(UUID.randomUUID());
    }

    @Test
    void devolveDoMaisNovoParaOMaisAntigoSoDoProdutoPedido() {
        ProdutoId orbe = produto();
        ProdutoId anel = produto();
        Ajuste entrada = new Ajuste(orbe, TipoDeAjuste.ENTRADA, 10, 0, 10, AGORA);
        Ajuste perda = new Ajuste(orbe, TipoDeAjuste.PERDA, 2, 10, 8, AGORA.plusSeconds(60));
        Ajuste correcao = new Ajuste(orbe, TipoDeAjuste.CORRECAO, 0, 8, 0, AGORA.plusSeconds(120));
        historico().registrar(entrada);
        historico().registrar(new Ajuste(anel, TipoDeAjuste.ENTRADA, 3, 0, 3, AGORA));
        historico().registrar(perda);
        historico().registrar(correcao);

        assertThat(historico().doProduto(orbe, 10)).containsExactly(correcao, perda, entrada);
        assertThat(historico().doProduto(produto(), 10)).isEmpty();
    }

    /** Dois ajustes no mesmo instante ainda têm ordem: a de gravação. */
    @Test
    void oLimiteCortaOsMaisAntigosMesmoNoMesmoInstante() {
        ProdutoId orbe = produto();
        for (int i = 1; i <= 5; i++) {
            historico().registrar(new Ajuste(orbe, TipoDeAjuste.ENTRADA, i, 0, i, AGORA));
        }

        assertThat(historico().doProduto(orbe, 2)).extracting(Ajuste::quantidade).containsExactly(5, 4);
    }
}
