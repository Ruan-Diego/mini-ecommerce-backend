package com.ruandiego.mini.pagamento.application.port.out;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;

import java.time.Instant;
import java.util.Optional;

/**
 * Port de saída do gateway de pagamento (a operadora). Hoje o adapter é fake (GatewayFakeAdapter); trocar
 * por uma operadora de verdade é escrever outro adapter, sem tocar nos use cases.
 */
public interface GatewayPagamento {

    record ResultadoCartao(String transacaoId, boolean aprovado, String motivoRecusa) {
    }

    record CobrancaPix(String transacaoId, String codigoCopiaECola) {
    }

    /**
     * Cobra o valor total, dividido em `parcelas` (1 = à vista).
     *
     * `chave` identifica a tentativa para a operadora: se a cobrança foi feita mas a resposta se perdeu (ou a nossa
     * transação não confirmou), a repetição com a mesma chave não cobra duas vezes.
     *
     * @throws com.ruandiego.mini.pagamento.application.ServicoIndisponivelException se o gateway não respondeu
     */
    ResultadoCartao cobrarCartao(Dinheiro valor, String numeroCartao, int parcelas, String chave);

    CobrancaPix gerarPix(Dinheiro valor, Instant expiraEm, String chave);

    void estornar(String transacaoId);

    /**
     * Pergunta à operadora em que pé está a transação.
     *
     * @return o evento correspondente, ou vazio se ela ainda está pendente ou em análise
     * @throws com.ruandiego.mini.pagamento.application.ServicoIndisponivelException se o gateway não respondeu
     */
    Optional<Evento> consultarEvento(String transacaoId);
}
