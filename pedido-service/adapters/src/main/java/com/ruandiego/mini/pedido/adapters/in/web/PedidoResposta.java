package com.ruandiego.mini.pedido.adapters.in.web;

import com.ruandiego.mini.pedido.domain.model.EnderecoEntrega;
import com.ruandiego.mini.pedido.domain.model.ItemPedido;
import com.ruandiego.mini.pedido.domain.model.PagamentoDoPedido;
import com.ruandiego.mini.pedido.domain.model.Pedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Pedido como o REST o devolve. Valores em reais como número; datas em ISO-8601 (UTC).
 * Sem cupom, `cupom` é nulo e `desconto` é zero. `total` = subtotal − desconto + frete.
 * `numero` é o que se mostra ao cliente; `id` é o que vai na URL. `pagamento` é nulo até ser aprovado.
 */
record PedidoResposta(String id, long numero, String status, List<Mudanca> historico, List<Item> itens, Endereco endereco, FreteResposta frete,
                      BigDecimal subtotal, String cupom, BigDecimal desconto, BigDecimal total, Pagamento pagamento,
                      String codigoRastreio, Instant criadoEm, Instant atualizadoEm) {

    record Mudanca(String status, Instant em) {

        static List<Mudanca> de(Pedido pedido) {
            return pedido.historico().stream().map(m -> new Mudanca(m.status().name(), m.em())).toList();
        }
    }

    record Pagamento(String metodo, int parcelas, String finalCartao) {

        static Pagamento de(Pedido pedido) {
            PagamentoDoPedido p = pedido.pagamento();
            return p == null ? null : new Pagamento(p.metodo(), p.parcelas(), p.finalCartao());
        }
    }

    record Item(String produtoId, String nome, BigDecimal precoUnitario, int quantidade, BigDecimal subtotal) {

        static Item de(ItemPedido item) {
            return new Item(item.produtoId().toString(), item.nome(), item.precoUnitario().valor(), item.quantidade(),
                    item.subtotal().valor());
        }
    }

    record Endereco(String destinatario, String cep, String logradouro, String numero, String complemento,
                    String bairro, String cidade, String uf) {

        static Endereco de(EnderecoEntrega e) {
            return new Endereco(e.destinatario(), e.cep(), e.logradouro(), e.numero(), e.complemento(), e.bairro(),
                    e.cidade(), e.uf());
        }
    }

    static String codigoDoCupom(Pedido pedido) {
        return pedido.desconto() == null ? null : pedido.desconto().cupom();
    }

    static PedidoResposta de(Pedido pedido) {
        return new PedidoResposta(pedido.id().toString(), pedido.numero(), pedido.status().name(), Mudanca.de(pedido),
                pedido.itens().stream().map(Item::de).toList(), Endereco.de(pedido.endereco()),
                FreteResposta.de(pedido.frete()), pedido.subtotal().valor(), codigoDoCupom(pedido),
                pedido.valorDoDesconto().valor(), pedido.total().valor(), Pagamento.de(pedido),
                pedido.codigoRastreio(), pedido.criadoEm(), pedido.atualizadoEm());
    }
}
