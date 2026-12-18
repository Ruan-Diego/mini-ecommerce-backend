package com.ruandiego.mini.pedido.application.service;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.ConflitoException;
import com.ruandiego.mini.pedido.application.NaoEncontradoException;
import com.ruandiego.mini.pedido.application.memoria.CalculadoraFreteEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.CatalogoConsultaEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.ChavesDeIdempotenciaEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.CupomConsultaEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.NumeradorDePedidosEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.OutboxEmMemoria;
import com.ruandiego.mini.pedido.application.memoria.PedidoRepositoryEmMemoria;
import com.ruandiego.mini.pedido.application.port.in.CotarFreteUseCase;
import com.ruandiego.mini.pedido.application.port.in.CriarPedidoUseCase.Comando;
import com.ruandiego.mini.pedido.application.port.in.CriarPedidoUseCase.CupomVisto;
import com.ruandiego.mini.pedido.application.port.in.CriarPedidoUseCase.ItemSolicitado;
import com.ruandiego.mini.pedido.application.port.out.CatalogoConsulta;
import com.ruandiego.mini.pedido.domain.RegraDeNegocioException;
import com.ruandiego.mini.pedido.domain.TransicaoDeStatusInvalida;
import com.ruandiego.mini.pedido.domain.model.ClienteId;
import com.ruandiego.mini.pedido.domain.model.Desconto;
import com.ruandiego.mini.pedido.domain.model.EnderecoEntrega;
import com.ruandiego.mini.pedido.domain.model.Medidas;
import com.ruandiego.mini.pedido.domain.model.Pedido;
import com.ruandiego.mini.pedido.domain.model.PedidoId;
import com.ruandiego.mini.pedido.domain.model.ProdutoId;
import com.ruandiego.mini.pedido.domain.model.StatusPedido;
import com.ruandiego.mini.pedido.domain.model.Volume;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Use cases do pedido sobre os adapters em memória: sem Spring, sem banco, sem mocks. */
class PedidoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-20T10:00:00Z");
    private static final ClienteId ANA = new ClienteId("ana");
    private static final ClienteId BETO = new ClienteId("beto");

    private final PedidoRepositoryEmMemoria pedidos = new PedidoRepositoryEmMemoria();
    private final CatalogoConsultaEmMemoria catalogo = new CatalogoConsultaEmMemoria();
    private final OutboxEmMemoria outbox = new OutboxEmMemoria();
    private final CupomConsultaEmMemoria cupons = new CupomConsultaEmMemoria();
    private final CalculadoraFreteEmMemoria frete = new CalculadoraFreteEmMemoria();
    private final PedidoService service = new PedidoService(pedidos, frete, catalogo, cupons,
            new NumeradorDePedidosEmMemoria(), new ChavesDeIdempotenciaEmMemoria(), outbox, Clock.fixed(AGORA, ZoneOffset.UTC));

    private final ProdutoId teclado = new ProdutoId(UUID.randomUUID());
    private final ProdutoId mouse = new ProdutoId(UUID.randomUUID());

    @BeforeEach
    void catalogoComDoisProdutos() {
        catalogo.cadastrar(new CatalogoConsulta.Produto(teclado, "Teclado", Dinheiro.de("200.00")));
        catalogo.cadastrar(new CatalogoConsulta.Produto(mouse, "Mouse", Dinheiro.de("80.00")));
    }

    private static EnderecoEntrega endereco() {
        return new EnderecoEntrega("Ana Souza", "01310-100", "Av. Paulista", "1000", null, "Bela Vista", "São Paulo", "SP");
    }

    private Comando comando(ClienteId cliente, String frete, ItemSolicitado... itens) {
        return new Comando(cliente, List.of(itens), endereco(), frete);
    }

    private ItemSolicitado item(ProdutoId id, int quantidade, String precoVisto) {
        return new ItemSolicitado(id, quantidade, Dinheiro.de(precoVisto));
    }

    // ---- criar ----

    @Test
    void criaOPedidoComPrecoENomeDoCatalogoEFreteEscolhido() {
        Pedido pedido = service.criar(comando(ANA, "expresso", item(teclado, 1, "200.00"), item(mouse, 2, "80.00")));

        assertThat(pedido.status()).isEqualTo(StatusPedido.AGUARDANDO_PAGAMENTO);
        assertThat(pedido.itens()).extracting(i -> i.nome()).containsExactly("Teclado", "Mouse");
        assertThat(pedido.subtotal()).isEqualTo(Dinheiro.de("360.00"));
        assertThat(pedido.frete().codigo()).isEqualTo("expresso");
        assertThat(pedido.total()).isEqualTo(Dinheiro.de("394.90"));
        assertThat(pedidos.buscarPorId(pedido.id())).isPresent();
    }

    @Test
    void cadaPedidoRecebeOProximoNumero() {
        Pedido primeiro = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));
        Pedido segundo = service.criar(comando(BETO, "padrao", item(teclado, 1, "200.00")));

        assertThat(primeiro.numero()).isEqualTo(10_001);
        assertThat(segundo.numero()).isEqualTo(10_002);
    }

    private Comando comChave(ClienteId cliente, String chave, int quantidade) {
        return new Comando(cliente, List.of(item(teclado, quantidade, "200.00")), endereco(), "padrao", null, chave);
    }

    @Test
    void repetirComAMesmaChaveDevolveOMesmoPedidoSemCriarOutro() {
        Pedido primeiro = service.criar(comChave(ANA, "chave-1", 1));
        // O preço mudou entre as duas tentativas: a repetição não revalida nada, o pedido já existe.
        catalogo.cadastrar(new CatalogoConsulta.Produto(teclado, "Teclado", Dinheiro.de("999.00")));
        Pedido repetido = service.criar(comChave(ANA, "chave-1", 1));

        assertThat(repetido.id()).isEqualTo(primeiro.id());
        assertThat(pedidos.listarPorCliente(ANA)).hasSize(1);
        assertThat(outbox.tiposGravados()).containsExactly("pedido.criado");
    }

    @Test
    void aMesmaChaveComOutraCompraEhRecusadaEDeOutroClienteEhOutroPedido() {
        Pedido daAna = service.criar(comChave(ANA, "chave-1", 1));

        assertThatThrownBy(() -> service.criar(comChave(ANA, "chave-1", 2))).isInstanceOf(RegraDeNegocioException.class);
        assertThat(service.criar(comChave(BETO, "chave-1", 1)).id()).isNotEqualTo(daAna.id());
    }

    @Test
    void semChaveCadaRequisicaoCriaUmPedido() {
        service.criar(comChave(ANA, null, 1));
        service.criar(comChave(ANA, null, 1));

        assertThat(pedidos.listarPorCliente(ANA)).hasSize(2);
    }

    @Test
    void gravaOEventoPedidoCriadoNaOutboxEnaoDeixaEventoPendenteNoAgregado() {
        Pedido pedido = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));

        assertThat(outbox.tiposGravados()).containsExactly("pedido.criado");
        assertThat(pedido.eventosPendentes()).isEmpty();
    }

    @Test
    void somaItensRepetidosDoMesmoProduto() {
        Pedido pedido = service.criar(comando(ANA, "padrao", item(mouse, 2, "80.00"), item(mouse, 3, "80.00")));

        assertThat(pedido.itens()).singleElement().satisfies(i -> assertThat(i.quantidade()).isEqualTo(5));
    }

    @Test
    void recusaQuandoOsItensRepetidosPassamDoLimiteDeDezUnidades() {
        assertThatThrownBy(() -> service.criar(comando(ANA, "padrao", item(mouse, 6, "80.00"), item(mouse, 6, "80.00"))))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaComConflitoQuandoOPrecoDoCatalogoMudou() {
        catalogo.cadastrar(new CatalogoConsulta.Produto(teclado, "Teclado", Dinheiro.de("250.00")));

        assertThatThrownBy(() -> service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00"))))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("Teclado");
        assertThat(pedidos.listarPorCliente(ANA)).isEmpty();
        assertThat(outbox.tiposGravados()).isEmpty();
    }

    @Test
    void recusaProdutoQueNaoExisteNoCatalogo() {
        assertThatThrownBy(() -> service.criar(comando(ANA, "padrao", item(new ProdutoId(UUID.randomUUID()), 1, "10.00"))))
                .isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    void recusaOpcaoDeFreteInexistente() {
        assertThatThrownBy(() -> service.criar(comando(ANA, "sedex-10", item(teclado, 1, "200.00"))))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("frete");
    }

    @Test
    void recusaPedidoSemItens() {
        assertThatThrownBy(() -> service.criar(new Comando(ANA, List.of(), endereco(), "padrao")))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    // ---- cupom ----

    private Comando comCupom(String codigo, String descontoVisto) {
        return new Comando(ANA, List.of(item(teclado, 1, "200.00")), endereco(), "padrao",
                new CupomVisto(codigo, Dinheiro.de(descontoVisto)), null);
    }

    @Test
    void oDescontoDoPedidoVemDeQuemEhDonoDoCupom() {
        cupons.cadastrar("BEMVINDO", Dinheiro.de("20.00"));

        Pedido pedido = service.criar(comCupom("BEMVINDO", "20.00"));

        assertThat(pedido.desconto()).isEqualTo(new Desconto("BEMVINDO", Dinheiro.de("20.00")));
        assertThat(pedido.total()).isEqualTo(pedido.subtotal().subtrair(Dinheiro.de("20.00")).somar(pedido.frete().valor()));
    }

    @Test
    void descontoInventadoPeloNavegadorOuCupomQueNaoValeMaisEhConflitoENadaEhCriado() {
        cupons.cadastrar("BEMVINDO", Dinheiro.de("20.00"));

        assertThatThrownBy(() -> service.criar(comCupom("BEMVINDO", "199.00")))
                .isInstanceOf(ConflitoException.class).hasMessageContaining("mudou de R$ 199,00 para R$ 20,00");
        assertThatThrownBy(() -> service.criar(comCupom("VENCIDO", "20.00")))
                .isInstanceOf(ConflitoException.class).hasMessageContaining("não vale mais");

        assertThat(pedidos.listarPorCliente(ANA)).isEmpty();
        assertThat(outbox.tiposGravados()).isEmpty();
    }

    // ---- consultar ----

    @Test
    void listaSoOsPedidosDoCliente() {
        Pedido deAna = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));
        service.criar(comando(BETO, "padrao", item(mouse, 1, "80.00")));

        assertThat(service.meusPedidos(ANA)).extracting(Pedido::id).containsExactly(deAna.id());
    }

    @Test
    void obterPedidoDeOutroClienteEhNaoEncontrado() {
        Pedido deAna = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));

        assertThat(service.obter(ANA, deAna.id()).id()).isEqualTo(deAna.id());
        assertThatThrownBy(() -> service.obter(BETO, deAna.id())).isInstanceOf(NaoEncontradoException.class);
        assertThatThrownBy(() -> service.obter(ANA, PedidoId.novo())).isInstanceOf(NaoEncontradoException.class);
    }

    // ---- cancelar ----

    @Test
    void cancelaOPedidoDoClienteEGravaOEvento() {
        Pedido pedido = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));

        Pedido cancelado = service.cancelar(ANA, pedido.id());

        assertThat(cancelado.status()).isEqualTo(StatusPedido.CANCELADO);
        assertThat(pedidos.buscarPorId(pedido.id()).orElseThrow().status()).isEqualTo(StatusPedido.CANCELADO);
        assertThat(outbox.tiposGravados()).containsExactly("pedido.criado", "pedido.cancelado");
    }

    @Test
    void naoCancelaPedidoDeOutroCliente() {
        Pedido pedido = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));

        assertThatThrownBy(() -> service.cancelar(BETO, pedido.id())).isInstanceOf(NaoEncontradoException.class);
        assertThat(pedidos.buscarPorId(pedido.id()).orElseThrow().status()).isEqualTo(StatusPedido.AGUARDANDO_PAGAMENTO);
    }

    @Test
    void naoCancelaPedidoJaEnviadoENaoGravaEvento() {
        Pedido pedido = service.criar(comando(ANA, "padrao", item(teclado, 1, "200.00")));
        Pedido enviado = pedidos.buscarPorId(pedido.id()).orElseThrow();
        enviado.marcarComoPago(AGORA);
        enviado.iniciarSeparacao(AGORA);
        enviado.enviar("BR123456789", AGORA);
        pedidos.salvar(enviado);

        assertThatThrownBy(() -> service.cancelar(ANA, pedido.id())).isInstanceOf(TransicaoDeStatusInvalida.class);
        assertThat(pedidos.buscarPorId(pedido.id()).orElseThrow().status()).isEqualTo(StatusPedido.ENVIADO);
        assertThat(outbox.tiposGravados()).containsExactly("pedido.criado");
    }

    // ---- frete ----

    @Test
    void cotaFreteNormalizandoOCep() {
        assertThat(service.cotar("01310-100", Dinheiro.de("100.00"), List.of())).extracting(f -> f.codigo())
                .containsExactly("padrao", "expresso");
    }

    /** Se a cotação e a criação mandassem volumes diferentes, o cliente veria um frete e pagaria outro. */
    @Test
    void aCotacaoEOPedidoMandamOsMesmosVolumes() {
        Medidas caixa = new Medidas(5, 20, 45, 900);
        catalogo.cadastrar(new CatalogoConsulta.Produto(teclado, "Teclado", Dinheiro.de("200.00"), caixa));

        service.cotar("01310100", Dinheiro.de("480.00"), List.of(new CotarFreteUseCase.Item(teclado, 1),
                new CotarFreteUseCase.Item(mouse, 1), new CotarFreteUseCase.Item(teclado, 1)));
        List<Volume> daCotacao = frete.ultimosVolumes();
        service.criar(comando(ANA, "padrao", item(teclado, 2, "200.00"), item(mouse, 1, "80.00")));

        assertThat(daCotacao).containsExactly(
                new Volume(teclado, 2, Dinheiro.de("200.00"), Optional.of(caixa)),
                new Volume(mouse, 1, Dinheiro.de("80.00"), Optional.empty()));
        assertThat(frete.ultimosVolumes()).isEqualTo(daCotacao);
    }

    @Test
    void cotacaoIgnoraProdutoDesconhecidoERecusaQuantidadeOuListaAbsurda() {
        service.cotar("01310100", Dinheiro.de("80.00"), List.of(new CotarFreteUseCase.Item(mouse, 1),
                new CotarFreteUseCase.Item(new ProdutoId(UUID.randomUUID()), 1)));
        assertThat(frete.ultimosVolumes()).extracting(Volume::produtoId).containsExactly(mouse);

        assertThatThrownBy(() -> service.cotar("01310100", Dinheiro.ZERO, List.of(new CotarFreteUseCase.Item(mouse, 0))))
                .isInstanceOf(RegraDeNegocioException.class);
        List<CotarFreteUseCase.Item> muitos = java.util.stream.Stream
                .generate(() -> new CotarFreteUseCase.Item(new ProdutoId(UUID.randomUUID()), 1)).limit(51).toList();
        assertThatThrownBy(() -> service.cotar("01310100", Dinheiro.ZERO, muitos)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaCepInvalidoNaCotacao() {
        assertThatThrownBy(() -> service.cotar("123", Dinheiro.de("100.00"), List.of())).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> service.cotar(null, Dinheiro.de("100.00"), List.of())).isInstanceOf(RegraDeNegocioException.class);
    }
}
