package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.kernel.AggregateRoot;
import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.RegraDeNegocioException;
import com.ruandiego.mini.pedido.domain.TransicaoDeStatusInvalida;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Agregado Pedido. Nasce em AGUARDANDO_PAGAMENTO e só muda de status pelos métodos abaixo, que passam
 * todos por {@link #transicionar}: é lá que a máquina de estados é imposta e o evento é registrado.
 * Os eventos ficam no agregado e só são publicados depois do commit, via outbox.
 *
 * O `id` (UUID) identifica o pedido entre sistemas; o `numero` é o que o cliente lê e diz ao suporte ("#10482").
 * Quem dá o número é o {@code NumeradorDePedidos} (port): uma sequência é detalhe do banco, não regra do domínio.
 */
public class Pedido extends AggregateRoot {

    public static final int TAMANHO_MAXIMO_RASTREIO = 40;

    private final PedidoId id;
    private final long numero;
    private final ClienteId clienteId;
    private final List<ItemPedido> itens;
    private final EnderecoEntrega endereco;
    private final Frete frete;
    private final Desconto desconto;
    private final Instant criadoEm;
    private final List<MudancaDeStatus> historico;
    private StatusPedido status;
    private PagamentoDoPedido pagamento;
    private Instant atualizadoEm;
    private String codigoRastreio;

    private Pedido(PedidoId id, long numero, ClienteId clienteId, List<ItemPedido> itens, EnderecoEntrega endereco, Frete frete,
                   Desconto desconto, StatusPedido status, List<MudancaDeStatus> historico, Instant criadoEm,
                   Instant atualizadoEm) {
        this.id = Objects.requireNonNull(id, "id");
        if (numero <= 0) {
            throw new RegraDeNegocioException("o número do pedido deve ser maior que zero");
        }
        this.numero = numero;
        this.clienteId = Objects.requireNonNull(clienteId, "clienteId");
        this.endereco = Objects.requireNonNull(endereco, "endereco");
        this.frete = Objects.requireNonNull(frete, "frete");
        this.desconto = desconto;
        this.itens = List.copyOf(itens);
        this.status = Objects.requireNonNull(status, "status");
        this.historico = new ArrayList<>(historico);
        this.criadoEm = Objects.requireNonNull(criadoEm, "criadoEm");
        this.atualizadoEm = Objects.requireNonNull(atualizadoEm, "atualizadoEm");
    }

    /** Cria um pedido sem cupom. */
    public static Pedido criar(long numero, ClienteId clienteId, List<ItemPedido> itens, EnderecoEntrega endereco,
                               Frete frete, Instant agora) {
        return criar(PedidoId.novo(), numero, clienteId, itens, endereco, frete, null, agora);
    }

    /** Cria um pedido novo, com a identidade já escolhida por quem chama. `desconto` é nulo quando não há cupom. Registra {@link PedidoCriado}. */
    public static Pedido criar(PedidoId id, long numero, ClienteId clienteId, List<ItemPedido> itens,
                               EnderecoEntrega endereco, Frete frete, Desconto desconto, Instant agora) {
        if (itens == null || itens.isEmpty()) {
            throw new RegraDeNegocioException("o pedido precisa de pelo menos um item");
        }
        Pedido pedido = new Pedido(id, numero, clienteId, itens, endereco, frete, desconto,
                StatusPedido.AGUARDANDO_PAGAMENTO,
                List.of(new MudancaDeStatus(StatusPedido.AGUARDANDO_PAGAMENTO, agora)), agora, agora);
        if (pedido.valorDoDesconto().compareTo(pedido.subtotal()) > 0) {
            throw new RegraDeNegocioException("o desconto não pode passar do subtotal dos itens");
        }
        if (!pedido.total().ehPositivo()) {
            throw new RegraDeNegocioException("o pedido precisa ter um valor a pagar");
        }
        List<PedidoCriado.Item> itensDoEvento = itens.stream()
                .map(i -> new PedidoCriado.Item(i.produtoId().toString(), i.quantidade()))
                .toList();
        pedido.registrar(new PedidoCriado(pedido.id.toString(), clienteId.toString(), pedido.total().valor(),
                itensDoEvento, agora));
        return pedido;
    }

    /**
     * Recria um pedido já persistido. Não registra evento: nada de novo aconteceu. `desconto`, `pagamento` e
     * `codigoRastreio` são nulos enquanto não existirem.
     */
    public static Pedido reconstituir(PedidoId id, long numero, ClienteId clienteId, List<ItemPedido> itens,
                                      EnderecoEntrega endereco, Frete frete, Desconto desconto, StatusPedido status,
                                      List<MudancaDeStatus> historico, PagamentoDoPedido pagamento, Instant criadoEm,
                                      Instant atualizadoEm, String codigoRastreio) {
        Pedido pedido = new Pedido(id, numero, clienteId, itens, endereco, frete, desconto, status, historico, criadoEm,
                atualizadoEm);
        pedido.pagamento = pagamento;
        pedido.codigoRastreio = codigoRastreio;
        return pedido;
    }

    /** Pago, sem dizer como: é o caso de uma mensagem publicada antes de o evento trazer o método. */
    public void marcarComoPago(Instant agora) {
        marcarComoPago(null, agora);
    }

    public void marcarComoPago(PagamentoDoPedido pagamento, Instant agora) {
        transicionar(StatusPedido.PAGO, agora);
        this.pagamento = pagamento;
    }

    public void iniciarSeparacao(Instant agora) {
        transicionar(StatusPedido.EM_SEPARACAO, agora);
    }

    /** Todo pedido enviado tem código de rastreio: sem ele o cliente não acompanha a entrega. */
    public void enviar(String codigoRastreio, Instant agora) {
        String codigo = codigoRastreio == null ? "" : codigoRastreio.strip();
        if (codigo.isEmpty()) {
            throw new RegraDeNegocioException("o código de rastreio é obrigatório para enviar o pedido");
        }
        if (codigo.length() > TAMANHO_MAXIMO_RASTREIO) {
            throw new RegraDeNegocioException(
                    "o código de rastreio tem no máximo " + TAMANHO_MAXIMO_RASTREIO + " caracteres");
        }
        transicionar(StatusPedido.ENVIADO, agora);
        this.codigoRastreio = codigo;
    }

    public void entregar(Instant agora) {
        transicionar(StatusPedido.ENTREGUE, agora);
    }

    public void cancelar(Instant agora) {
        transicionar(StatusPedido.CANCELADO, agora);
    }

    /**
     * A aprovação do pagamento chegou tarde: o pedido já tinha sido cancelado. Não há transição de status, mas o
     * fato precisa sair daqui, porque só o pedido sabe que está cancelado e o cliente tem dinheiro a receber de volta.
     */
    public void recusarPagamentoTardio(Instant agora) {
        if (status != StatusPedido.CANCELADO) {
            throw new RegraDeNegocioException("só um pedido cancelado recusa um pagamento aprovado");
        }
        registrar(new PagamentoNaoAceito(id.toString(), clienteId.toString(), agora));
    }

    private void transicionar(StatusPedido destino, Instant agora) {
        if (!status.podeIrPara(destino)) {
            throw new TransicaoDeStatusInvalida(status, destino);
        }
        StatusPedido anterior = status;
        status = destino;
        atualizadoEm = agora;
        historico.add(new MudancaDeStatus(destino, agora));
        registrar(new PedidoStatusAlterado(id.toString(), clienteId.toString(), anterior.name(), destino.name(), agora));
    }

    public Dinheiro subtotal() {
        return itens.stream().map(ItemPedido::subtotal).reduce(Dinheiro.ZERO, Dinheiro::somar);
    }

    /** Itens − desconto + frete. O cupom nunca desconta o frete. */
    public Dinheiro total() {
        return subtotal().subtrair(valorDoDesconto()).somar(frete.valor());
    }

    /** Zero quando não há cupom. */
    public Dinheiro valorDoDesconto() {
        return desconto == null ? Dinheiro.ZERO : desconto.valor();
    }

    public PedidoId id() {
        return id;
    }

    public long numero() {
        return numero;
    }

    public ClienteId clienteId() {
        return clienteId;
    }

    public List<ItemPedido> itens() {
        return itens;
    }

    public EnderecoEntrega endereco() {
        return endereco;
    }

    public Frete frete() {
        return frete;
    }

    /** Nulo quando a compra foi feita sem cupom. */
    public Desconto desconto() {
        return desconto;
    }

    public StatusPedido status() {
        return status;
    }

    /** Os status por que o pedido passou, do primeiro ao atual. */
    public List<MudancaDeStatus> historico() {
        return List.copyOf(historico);
    }

    /** Nulo até o pagamento ser aprovado. */
    public PagamentoDoPedido pagamento() {
        return pagamento;
    }

    public Instant criadoEm() {
        return criadoEm;
    }

    public Instant atualizadoEm() {
        return atualizadoEm;
    }

    /** Preenchido no envio; nulo antes disso. */
    public String codigoRastreio() {
        return codigoRastreio;
    }
}
