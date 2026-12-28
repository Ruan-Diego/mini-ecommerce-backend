package com.ruandiego.mini.pagamento.application.service;

import com.ruandiego.mini.pagamento.application.ServicoIndisponivelException;
import com.ruandiego.mini.pagamento.application.port.in.ConferirPixPendentesUseCase;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Evento;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase.Resultado;
import com.ruandiego.mini.pagamento.application.port.out.GatewayPagamento;
import com.ruandiego.mini.pagamento.application.port.out.PagamentoRepository;
import com.ruandiego.mini.pagamento.domain.model.Pagamento;

import java.util.Optional;

/**
 * Confere os Pix pendentes no gateway. O que encontra segue pelo mesmo caminho do webhook
 * ({@link ProcessarEventoDoGatewayUseCase}), que é idempotente: se os dois avisarem, só o primeiro tem efeito.
 *
 * Fica fora do PagamentoService porque não pode rodar numa transação só: são várias chamadas de rede. Cada evento
 * abre a própria transação ao ser processado.
 */
public class ConferenciaDePixService implements ConferirPixPendentesUseCase {

    private static final int LOTE = 100;

    private final PagamentoRepository pagamentos;
    private final GatewayPagamento gateway;
    private final ProcessarEventoDoGatewayUseCase processar;

    public ConferenciaDePixService(PagamentoRepository pagamentos, GatewayPagamento gateway,
                                   ProcessarEventoDoGatewayUseCase processar) {
        this.pagamentos = pagamentos;
        this.gateway = gateway;
        this.processar = processar;
    }

    @Override
    public int conferirPendentes() {
        int mudaram = 0;
        for (Pagamento pagamento : pagamentos.listarPixPendentes(LOTE)) {
            try {
                Optional<Evento> evento = gateway.consultarEvento(pagamento.transacaoId());
                if (evento.isPresent()
                        && processar.processar(pagamento.transacaoId(), evento.get()) == Resultado.PROCESSADO) {
                    mudaram++;
                }
            } catch (ServicoIndisponivelException e) {
                // Uma consulta que falhou não impede as outras: este Pix segue pendente e entra na próxima rodada.
            }
        }
        return mudaram;
    }
}
