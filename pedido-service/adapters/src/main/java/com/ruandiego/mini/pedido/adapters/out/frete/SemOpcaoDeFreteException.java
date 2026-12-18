package com.ruandiego.mini.pedido.adapters.out.frete;

import com.ruandiego.mini.pedido.application.ServicoIndisponivelException;

/**
 * A transportadora respondeu, mas não atende este envio (trecho ou tamanho). Também cai no frete fixo, só que não é
 * defeito dela: não adianta repetir e não conta para abrir o circuito.
 */
class SemOpcaoDeFreteException extends ServicoIndisponivelException {

    SemOpcaoDeFreteException(String mensagem) {
        super(mensagem, null);
    }
}
