package com.ruandiego.mini.pagamento.application.port.out;

import com.ruandiego.mini.pagamento.domain.model.ClienteId;

import java.util.UUID;

/**
 * Port de saída que lembra qual recurso cada `Idempotency-Key` criou. Serve para a repetição que o cliente não vê: a
 * resposta se perdeu na rede, o navegador tentou de novo, e o segundo pedido não pode virar outra compra.
 *
 * Deve ser a PRIMEIRA coisa da transação que cria o recurso. Assim, se duas requisições iguais chegam juntas, a
 * segunda espera a primeira terminar: se ela confirmou, a segunda recebe o recurso dela; se desfez (erro), a chave
 * volta a ficar livre e a segunda segue como se fosse a primeira.
 */
public interface ChavesDeIdempotencia {

    /** O recurso dono da chave e a impressão da requisição que o criou. */
    record Registro(UUID recurso, String impressao) {
    }

    /**
     * Reserva a chave para `recurso`, se ninguém a usou ainda. A chave vale por cliente.
     *
     * @return o dono da chave: `recurso`, se a chave era nova; ou o recurso criado da outra vez.
     */
    Registro reservar(ClienteId cliente, String chave, UUID recurso, String impressao);
}
