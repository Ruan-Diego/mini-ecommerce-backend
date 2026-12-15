package com.ruandiego.mini.estoque.adapters.in.web;

import com.ruandiego.mini.estoque.application.port.in.AjustarEstoqueUseCase;
import com.ruandiego.mini.estoque.application.port.in.ConsultarEstoqueUseCase;
import com.ruandiego.mini.estoque.domain.model.ItemEstoque;
import com.ruandiego.mini.estoque.domain.model.ProdutoId;
import com.ruandiego.mini.estoque.domain.model.TipoDeAjuste;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST do estoque. Adapter de entrada: traduz HTTP para os ports de entrada. A consulta é pública (a vitrine
 * mostra disponibilidade); o ajuste é de administrador (regra no SegurancaConfig e no gateway).
 */
@RestController
class EstoqueController {

    private final ConsultarEstoqueUseCase consultar;
    private final AjustarEstoqueUseCase ajustar;

    EstoqueController(ConsultarEstoqueUseCase consultar, AjustarEstoqueUseCase ajustar) {
        this.consultar = consultar;
        this.ajustar = ajustar;
    }

    @GetMapping("/estoque/{produtoId}")
    EstoqueResposta obter(@PathVariable String produtoId) {
        return EstoqueResposta.de(consultar.consultar(produtoId(produtoId)));
    }

    /**
     * Saldo de uma página de produtos: `?ids=a,b,c` (até 100). Produto sem estoque cadastrado não vem na lista. Uma
     * chamada só para a página inteira, em vez de uma por card.
     */
    @GetMapping("/estoque")
    List<EstoqueResposta> obterVarios(@RequestParam List<String> ids) {
        return consultar.consultarVarios(ids.stream().map(EstoqueController::produtoId).toList()).stream()
                .map(EstoqueResposta::de).toList();
    }

    @PutMapping("/admin/estoque/{produtoId}")
    EstoqueResposta definir(@PathVariable String produtoId, @Valid @RequestBody AjusteRequisicao corpo) {
        ItemEstoque item = ajustar.definirDisponivel(produtoId(produtoId), corpo.disponivel());
        return EstoqueResposta.de(item);
    }

    /** Ajuste com motivo (entrada, perda ou correção): ver {@link AjustarEstoqueUseCase#ajustar}. */
    @PostMapping("/admin/estoque/{produtoId}/ajustes")
    EstoqueResposta ajustar(@PathVariable String produtoId, @Valid @RequestBody AjusteComMotivoRequisicao corpo) {
        ItemEstoque item = ajustar.ajustar(produtoId(produtoId), tipo(corpo.tipo()), corpo.quantidade());
        return EstoqueResposta.de(item);
    }

    private static TipoDeAjuste tipo(String texto) {
        try {
            return TipoDeAjuste.valueOf(texto.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new RequisicaoInvalidaException("tipo de ajuste desconhecido: " + texto + " (use ENTRADA, PERDA ou CORRECAO)");
        }
    }

    static ProdutoId produtoId(String texto) {
        try {
            return ProdutoId.de(texto);
        } catch (IllegalArgumentException e) {
            throw new RequisicaoInvalidaException("produtoId inválido: " + texto);
        }
    }
}
