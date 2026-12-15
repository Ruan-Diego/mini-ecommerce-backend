package com.ruandiego.mini.pedido.application.port.in;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.model.Frete;
import com.ruandiego.mini.pedido.domain.model.ProdutoId;

import java.util.List;

/** Opções de frete para um CEP, um subtotal e os itens da compra. */
public interface CotarFreteUseCase {

    /** Um pedido tem poucos produtos diferentes; o limite evita que uma cotação vire centenas de chamadas ao catálogo. */
    int MAXIMO_DE_PRODUTOS = 50;

    record Item(ProdutoId produtoId, int quantidade) {
    }

    /**
     * Com os itens, o frete usa o tamanho e o peso de cada produto, e é o mesmo que o pedido vai conferir ao ser
     * criado. `itens` vazio cota com um pacote padrão (ex.: simulador sem carrinho).
     */
    List<Frete> cotar(String cep, Dinheiro subtotal, List<Item> itens);
}
