package com.ruandiego.mini.pagamento.application.service;

import com.ruandiego.mini.pagamento.application.ConflitoException;
import com.ruandiego.mini.pagamento.application.Impressao;
import com.ruandiego.mini.pagamento.application.NaoEncontradoException;
import com.ruandiego.mini.pagamento.application.port.in.ConsultarPagamentosUseCase;
import com.ruandiego.mini.pagamento.application.port.in.EstornarPagamentoUseCase;
import com.ruandiego.mini.pagamento.application.port.in.ExpirarPixVencidosUseCase;
import com.ruandiego.mini.pagamento.application.port.in.IniciarPagamentoUseCase;
import com.ruandiego.mini.pagamento.application.port.in.ProcessarEventoDoGatewayUseCase;
import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pagamento.application.port.out.EventosDoGatewayProcessados;
import com.ruandiego.mini.pagamento.application.port.out.GatewayPagamento;
import com.ruandiego.mini.pagamento.application.port.out.PagamentoRepository;
import com.ruandiego.mini.pagamento.application.port.out.PedidosCancelados;
import com.ruandiego.mini.pagamento.application.port.out.PublicadorEventos;
import com.ruandiego.mini.pagamento.domain.RegraDeNegocioException;
import com.ruandiego.mini.pagamento.domain.model.CartaoUsado;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;
import com.ruandiego.mini.pagamento.domain.model.MetodoPagamento;
import com.ruandiego.mini.pagamento.domain.model.Pagamento;
import com.ruandiego.mini.pagamento.domain.model.PagamentoId;
import com.ruandiego.mini.pagamento.domain.model.PedidoId;
import com.ruandiego.mini.pagamento.domain.model.StatusPagamento;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Implementa os use cases do pagamento. Não conhece Spring nem HTTP: orquestra domínio e ports. A transação
 * é aberta pelo wiring (PagamentoConfig): salvar o pagamento, registrar o webhook como tratado e gravar os
 * eventos na outbox acontecem juntos, ou nenhum dos três.
 */
public class PagamentoService implements IniciarPagamentoUseCase, ConsultarPagamentosUseCase,
        ProcessarEventoDoGatewayUseCase, EstornarPagamentoUseCase, ExpirarPixVencidosUseCase {

    private static final int LOTE_DE_EXPIRACAO = 100;

    private final PagamentoRepository pagamentos;
    private final GatewayPagamento gateway;
    private final EventosDoGatewayProcessados processados;
    private final PedidosCancelados cancelados;
    private final ChavesDeIdempotencia chaves;
    private final PublicadorEventos publicador;
    private final Clock relogio;

    public PagamentoService(PagamentoRepository pagamentos, GatewayPagamento gateway,
                            EventosDoGatewayProcessados processados, PedidosCancelados cancelados,
                            ChavesDeIdempotencia chaves, PublicadorEventos publicador, Clock relogio) {
        this.pagamentos = pagamentos;
        this.gateway = gateway;
        this.processados = processados;
        this.cancelados = cancelados;
        this.chaves = chaves;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Override
    public Pagamento iniciar(Comando comando) {
        Instant agora = relogio.instant();
        // Valida antes de falar com o gateway: um pedido de 4 parcelas não pode virar cobrança.
        CartaoUsado cartao = cartaoUsado(comando);
        PagamentoId id = PagamentoId.novo();
        String chaveNoGateway = id.toString();
        if (comando.chaveIdempotencia() != null) {
            // Antes de ler ou cobrar, e na mesma transação: ver ChavesDeIdempotencia. O número do cartão fica fora da
            // impressão: mesmo resumido, um número de cartão dá para descobrir por tentativa.
            String impressao = Impressao.de(comando.pedido(), comando.valor(), comando.metodo(), cartao);
            ChavesDeIdempotencia.Registro dono = chaves.reservar(comando.cliente(), comando.chaveIdempotencia(),
                    id.valor(), impressao);
            if (!dono.recurso().equals(id.valor())) {
                if (!dono.impressao().equals(impressao)) {
                    throw new RegraDeNegocioException("esta Idempotency-Key já foi usada em outro pagamento");
                }
                return obter(comando.cliente(), new PagamentoId(dono.recurso()));
            }
            chaveNoGateway = Impressao.de(comando.cliente(), comando.chaveIdempotencia());
        }
        exigirPedidoAbertoParaPagamento(comando.pedido(), agora);

        Pagamento pagamento;
        if (comando.metodo() == MetodoPagamento.CARTAO) {
            pagamento = Pagamento.cartao(id, comando.pedido(), comando.cliente(), comando.valor(), cartao, agora);
            GatewayPagamento.ResultadoCartao resultado = gateway.cobrarCartao(comando.valor(), comando.numeroCartao(),
                    cartao.parcelas(), chaveNoGateway);
            pagamento.vincularTransacao(resultado.transacaoId());
            if (resultado.aprovado()) {
                pagamento.aprovar(agora);
            } else {
                pagamento.recusar(resultado.motivoRecusa(), agora);
            }
        } else {
            pagamento = Pagamento.pix(id, comando.pedido(), comando.cliente(), comando.valor(), agora);
            GatewayPagamento.CobrancaPix cobranca = gateway.gerarPix(comando.valor(), pagamento.pixExpiraEm(),
                    chaveNoGateway);
            pagamento.vincularTransacao(cobranca.transacaoId());
            pagamento.definirCodigoPix(cobranca.codigoCopiaECola());
        }
        pagamentos.salvar(pagamento);
        registrarEventos(pagamento);
        return pagamento;
    }

    @Override
    public Pagamento obter(ClienteId cliente, PagamentoId id) {
        return pagamentos.buscarPorId(id)
                .filter(pagamento -> pagamento.clienteId().equals(cliente))
                .orElseThrow(() -> new NaoEncontradoException("pagamento " + id + " não encontrado"));
    }

    @Override
    public List<Pagamento> doPedido(ClienteId cliente, PedidoId pedido) {
        return pagamentos.listarPorPedido(pedido).stream()
                .filter(pagamento -> pagamento.clienteId().equals(cliente))
                .toList();
    }

    /**
     * Webhook do gateway. Duas travas tornam o reenvio inofensivo: se o pagamento já reflete o evento,
     * nada a fazer; e o registro (transação, evento) só deixa passar a primeira entrega, mesmo se duas
     * chegarem juntas. O registro e a mudança de status estão na mesma transação.
     *
     * Aprovação que chega depois do encerramento (Pix pago quando o job já o tinha expirado) não é erro do
     * gateway: o dinheiro entrou. O pagamento não volta a valer, o valor é devolvido na hora.
     */
    @Override
    public Resultado processar(String transacaoId, Evento evento) {
        Pagamento pagamento = pagamentos.buscarPorTransacao(transacaoId)
                .orElseThrow(() -> new NaoEncontradoException("transação " + transacaoId + " não encontrada"));
        if (jaReflete(pagamento.status(), evento)) {
            return Resultado.JA_PROCESSADO;
        }
        if (!processados.registrar(transacaoId, evento.name())) {
            return Resultado.JA_PROCESSADO;
        }
        Instant agora = relogio.instant();
        switch (evento) {
            case APROVADO -> {
                if (pagamento.status().encerradoSemCobranca()) {
                    pagamento.devolverAprovacaoTardia(agora);
                    gateway.estornar(pagamento.transacaoId());
                } else {
                    pagamento.aprovar(agora);
                }
            }
            case RECUSADO -> pagamento.recusar("recusado pelo gateway", agora);
            case ESTORNADO -> pagamento.estornar(agora);
        }
        pagamentos.salvar(pagamento);
        registrarEventos(pagamento);
        return Resultado.PROCESSADO;
    }

    @Override
    public Pagamento estornar(PagamentoId id) {
        Pagamento pagamento = pagamentos.buscarPorId(id)
                .orElseThrow(() -> new NaoEncontradoException("pagamento " + id + " não encontrado"));
        // Primeiro o domínio (recusa estornar o que não foi aprovado), depois o gateway: não se chama a
        // operadora por uma operação que a regra de negócio já vetou.
        pagamento.estornar(relogio.instant());
        gateway.estornar(pagamento.transacaoId());
        pagamentos.salvar(pagamento);
        registrarEventos(pagamento);
        return pagamento;
    }

    @Override
    public int expirarVencidos() {
        Instant agora = relogio.instant();
        List<Pagamento> vencidos = pagamentos.listarPixVencidos(agora, LOTE_DE_EXPIRACAO);
        for (Pagamento pagamento : vencidos) {
            pagamento.expirar(agora);
            pagamentos.salvar(pagamento);
            registrarEventos(pagamento);
        }
        return vencidos.size();
    }

    /**
     * O pagamento já está onde o evento o levaria, ou além: um estornado já passou por aprovado, e o Pix que
     * expirou aqui é o mesmo que o gateway depois avisa como cancelado.
     */
    private static boolean jaReflete(StatusPagamento status, Evento evento) {
        return switch (evento) {
            case APROVADO -> status == StatusPagamento.APROVADO || status == StatusPagamento.ESTORNADO;
            case RECUSADO -> status.encerradoSemCobranca();
            case ESTORNADO -> status == StatusPagamento.ESTORNADO;
        };
    }

    /** O número do cartão só é conferido no formato (13 a 19 dígitos) e nunca entra em mensagem de erro. */
    private static CartaoUsado cartaoUsado(Comando comando) {
        if (comando.metodo() == MetodoPagamento.CARTAO) {
            return CartaoUsado.de(comando.numeroCartao(), comando.parcelas());
        }
        if (comando.parcelas() != 1) {
            throw new RegraDeNegocioException("o Pix é sempre à vista");
        }
        return null;
    }

    /**
     * Um pedido só é pago uma vez, e só enquanto está aberto. O pedido-service cancela o pedido quando um pagamento
     * é recusado (cartão recusado ou Pix expirado), então uma nova tentativa depois de uma recusa, expiração ou
     * estorno seria cobrar um pedido cancelado: é recusada aqui, sem esperar o evento `pedido.cancelado` chegar.
     * O cancelamento por outra causa (estoque, expiração de 30 minutos, cliente) chega por esse evento e fica em
     * {@link PedidosCancelados}.
     */
    private void exigirPedidoAbertoParaPagamento(PedidoId pedido, Instant agora) {
        List<Pagamento> anteriores = pagamentos.listarPorPedido(pedido);
        boolean jaPago = anteriores.stream().anyMatch(p ->
                p.status() == StatusPagamento.APROVADO
                        || (p.status() == StatusPagamento.PENDENTE && !p.pixVencido(agora)));
        if (jaPago) {
            throw new ConflitoException("o pedido " + pedido + " já tem um pagamento aprovado ou em andamento");
        }
        if (!anteriores.isEmpty() || cancelados.estaCancelado(pedido)) {
            throw new ConflitoException("o pedido " + pedido + " foi cancelado (pagamento recusado, expirado ou "
                    + "estornado, ou cancelamento do pedido): refaça a compra");
        }
    }

    private void registrarEventos(Pagamento pagamento) {
        publicador.publicar(pagamento.eventosPendentes());
        pagamento.limparEventos();
    }
}
