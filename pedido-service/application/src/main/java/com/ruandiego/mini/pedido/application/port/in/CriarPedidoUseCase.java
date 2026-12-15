package com.ruandiego.mini.pedido.application.port.in;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.model.ClienteId;
import com.ruandiego.mini.pedido.domain.model.EnderecoEntrega;
import com.ruandiego.mini.pedido.domain.model.Pedido;
import com.ruandiego.mini.pedido.domain.model.ProdutoId;

import java.util.List;

/** Cria o pedido a partir do que o cliente viu no carrinho, conferindo preço atual e frete. */
public interface CriarPedidoUseCase {

    /** `precoVisto` é o preço que o cliente viu; se o catálogo já mudou, o pedido é recusado (conflito). */
    record ItemSolicitado(ProdutoId produtoId, int quantidade, Dinheiro precoVisto) {
    }

    /** O cupom do carrinho e o desconto que o cliente viu. Se o desconto já não é esse, o pedido é recusado (conflito). */
    record CupomVisto(String codigo, Dinheiro descontoVisto) {
    }

    /**
     * `cupom` é nulo quando a compra não tem cupom. `chaveIdempotencia` (opcional) identifica a tentativa: repetir o
     * comando com a mesma chave devolve o pedido já criado, em vez de criar outro.
     */
    record Comando(ClienteId cliente, List<ItemSolicitado> itens, EnderecoEntrega endereco, String freteCodigo,
                   CupomVisto cupom, String chaveIdempotencia) {

        public Comando(ClienteId cliente, List<ItemSolicitado> itens, EnderecoEntrega endereco, String freteCodigo) {
            this(cliente, itens, endereco, freteCodigo, null, null);
        }
    }

    Pedido criar(Comando comando);
}
