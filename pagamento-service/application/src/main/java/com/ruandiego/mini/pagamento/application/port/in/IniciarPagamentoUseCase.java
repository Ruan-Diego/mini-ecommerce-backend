package com.ruandiego.mini.pagamento.application.port.in;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;
import com.ruandiego.mini.pagamento.domain.model.MetodoPagamento;
import com.ruandiego.mini.pagamento.domain.model.Pagamento;
import com.ruandiego.mini.pagamento.domain.model.PedidoId;

/** Inicia o pagamento de um pedido, no cartão (resposta na hora) ou por Pix (pendente até o webhook). */
public interface IniciarPagamentoUseCase {

    /**
     * `numeroCartao` só vale para CARTAO: vai para o gateway e não é guardado nem registrado em lugar nenhum (só os
     * 4 últimos dígitos ficam). `parcelas` também: no Pix é sempre 1. `chaveIdempotencia` (opcional) identifica a
     * tentativa: repetir com a mesma chave devolve o pagamento já feito, em vez de cobrar de novo.
     */
    record Comando(ClienteId cliente, PedidoId pedido, Dinheiro valor, MetodoPagamento metodo, String numeroCartao,
                   int parcelas, String chaveIdempotencia) {

        /** À vista e sem chave de idempotência. */
        public Comando(ClienteId cliente, PedidoId pedido, Dinheiro valor, MetodoPagamento metodo, String numeroCartao) {
            this(cliente, pedido, valor, metodo, numeroCartao, 1, null);
        }
    }

    Pagamento iniciar(Comando comando);
}
