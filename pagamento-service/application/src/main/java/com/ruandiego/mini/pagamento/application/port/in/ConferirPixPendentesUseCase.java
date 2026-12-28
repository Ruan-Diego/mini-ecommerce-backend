package com.ruandiego.mini.pagamento.application.port.in;

/**
 * Pergunta ao gateway o estado dos Pix pendentes, sem esperar o webhook. Chamado por um agendador: cobre o webhook
 * que se perdeu e o ambiente local, onde o gateway não tem como nos chamar.
 */
public interface ConferirPixPendentesUseCase {

    /** Quantos pagamentos mudaram de estado nesta rodada. */
    int conferirPendentes();
}
