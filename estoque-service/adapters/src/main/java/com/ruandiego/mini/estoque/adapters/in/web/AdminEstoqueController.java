package com.ruandiego.mini.estoque.adapters.in.web;

import com.ruandiego.mini.estoque.application.port.in.ConsultarEstoqueAdminUseCase;
import com.ruandiego.mini.estoque.domain.model.Ajuste;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * Consultas do admin no estoque. O ajuste (PUT /admin/estoque/{id}) continua no EstoqueController. Quem pode
 * chamar `/admin/**` é decidido pela segurança (papel admin no gateway e no serviço), não por este adapter.
 */
@RestController
@RequestMapping("/admin")
class AdminEstoqueController {

    private final ConsultarEstoqueAdminUseCase consultar;

    AdminEstoqueController(ConsultarEstoqueAdminUseCase consultar) {
        this.consultar = consultar;
    }

    /** `?abaixoDe=5` filtra o estoque baixo; sem o parâmetro, lista tudo. Menor saldo primeiro. */
    @GetMapping("/estoque")
    List<EstoqueResposta> listar(@RequestParam(required = false) Integer abaixoDe) {
        return consultar.listar(abaixoDe).stream().map(EstoqueResposta::de).toList();
    }

    /** Indicador do painel que é do estoque; os de pedidos ficam em /api/pedidos/admin/indicadores. */
    @GetMapping("/indicadores")
    IndicadoresEstoqueResposta indicadores() {
        ConsultarEstoqueAdminUseCase.Indicadores i = consultar.indicadores();
        return new IndicadoresEstoqueResposta(i.estoqueBaixo(), i.limite());
    }

    /** Os ajustes manuais do produto com o motivo, do mais novo para o mais antigo. */
    @GetMapping("/estoque/{produtoId}/ajustes")
    List<AjusteResposta> ajustes(@PathVariable String produtoId, @RequestParam(defaultValue = "20") int limite) {
        return consultar.historicoDeAjustes(EstoqueController.produtoId(produtoId), limite).stream()
                .map(AjusteResposta::de).toList();
    }

    record AjusteResposta(String tipo, int quantidade, int disponivelAntes, int disponivelDepois, Instant em) {

        static AjusteResposta de(Ajuste a) {
            return new AjusteResposta(a.tipo().name(), a.quantidade(), a.disponivelAntes(), a.disponivelDepois(), a.em());
        }
    }

    record IndicadoresEstoqueResposta(long estoqueBaixo, int limite) {
    }
}
