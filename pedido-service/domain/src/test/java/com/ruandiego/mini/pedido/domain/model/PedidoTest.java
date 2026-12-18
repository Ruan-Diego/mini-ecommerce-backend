package com.ruandiego.mini.pedido.domain.model;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.RegraDeNegocioException;
import com.ruandiego.mini.pedido.domain.TransicaoDeStatusInvalida;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoTest {

    private static final Instant T0 = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-11-20T11:00:00Z");

    private static ItemPedido item(String preco, int quantidade) {
        return new ItemPedido(new ProdutoId(UUID.randomUUID()), "Peça", Dinheiro.de(preco), quantidade);
    }

    private static EnderecoEntrega endereco() {
        return new EnderecoEntrega("Ana Souza", "01310-100", "Av. Paulista", "1000", null, "Bela Vista", "São Paulo", "sp");
    }

    private static Frete frete() {
        return new Frete("padrao", "Padrão", Dinheiro.de("19.90"), 7);
    }

    private static Pedido novo() {
        return Pedido.criar(10_001, new ClienteId("cliente-1"), List.of(item("100.00", 2), item("50.50", 1)), endereco(), frete(), T0);
    }

    private static Pedido noStatus(StatusPedido status) {
        return Pedido.reconstituir(PedidoId.novo(), 10_001, new ClienteId("cliente-1"), List.of(item("10.00", 1)),
                endereco(), frete(), null, status, List.of(new MudancaDeStatus(status, T0)), null, T0, T0, null);
    }

    // ---- criação ----

    @Test
    void nasceAguardandoPagamentoComTotalSomandoItensEFrete() {
        Pedido pedido = novo();

        assertThat(pedido.status()).isEqualTo(StatusPedido.AGUARDANDO_PAGAMENTO);
        assertThat(pedido.subtotal()).isEqualTo(Dinheiro.de("250.50"));
        assertThat(pedido.total()).isEqualTo(Dinheiro.de("270.40"));
        assertThat(pedido.endereco().uf()).isEqualTo("SP");
        assertThat(pedido.endereco().cep()).isEqualTo("01310100");
    }

    @Test
    void oDescontoSaiDosItensENaoDoFrete() {
        Pedido pedido = Pedido.criar(PedidoId.novo(), 10_001, new ClienteId("cliente-1"), List.of(item("100.00", 2)), endereco(), frete(),
                new Desconto("BEMVINDO", Dinheiro.de("20.00")), T0);

        assertThat(pedido.subtotal()).isEqualTo(Dinheiro.de("200.00"));
        assertThat(pedido.valorDoDesconto()).isEqualTo(Dinheiro.de("20.00"));
        assertThat(pedido.total()).isEqualTo(Dinheiro.de("199.90"));
        assertThat(pedido.eventosPendentes()).singleElement().isInstanceOfSatisfying(PedidoCriado.class,
                evento -> assertThat(evento.total()).isEqualByComparingTo("199.90"));
    }

    @Test
    void recusaDescontoMaiorQueOsItensEPedidoSemNadaAPagar() {
        Frete gratis = new Frete("padrao", "Padrão", Dinheiro.ZERO, 7);

        assertThatThrownBy(() -> Pedido.criar(PedidoId.novo(), 10_001, new ClienteId("c"), List.of(item("10.00", 1)), endereco(), frete(),
                new Desconto("X", Dinheiro.de("10.01")), T0)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> Pedido.criar(PedidoId.novo(), 10_001, new ClienteId("c"), List.of(item("10.00", 1)), endereco(), gratis,
                new Desconto("X", Dinheiro.de("10.00")), T0)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> new Desconto(" ", Dinheiro.de("1.00"))).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> new Desconto("X", Dinheiro.ZERO)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void registraPedidoCriadoAoNascer() {
        Pedido pedido = novo();

        assertThat(pedido.eventosPendentes()).singleElement().isInstanceOfSatisfying(PedidoCriado.class, evento -> {
            assertThat(evento.tipo()).isEqualTo("pedido.criado");
            assertThat(evento.pedidoId()).isEqualTo(pedido.id().toString());
            assertThat(evento.total()).isEqualByComparingTo("270.40");
            assertThat(evento.itens()).hasSize(pedido.itens().size())
                    .allSatisfy(item -> assertThat(item.quantidade()).isPositive());
        });
    }

    @Test
    void reconstituirNaoRegistraEvento() {
        assertThat(noStatus(StatusPedido.PAGO).eventosPendentes()).isEmpty();
    }

    @Test
    void recusaPedidoSemItens() {
        assertThatThrownBy(() -> Pedido.criar(10_001, new ClienteId("c"), List.of(), endereco(), frete(), T0))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaItemComQuantidadeForaDoLimiteEPrecoNaoPositivo() {
        assertThatThrownBy(() -> item("10.00", 0)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> item("10.00", 11)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> item("0.00", 1)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaEnderecoComCepInvalidoEUfInvalida() {
        assertThatThrownBy(() -> new EnderecoEntrega("A", "123", "R", "1", null, "B", "C", "SP"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("CEP");
        assertThatThrownBy(() -> new EnderecoEntrega("A", "01310100", "R", "1", null, "B", "C", "SAO"))
                .isInstanceOf(RegraDeNegocioException.class).hasMessageContaining("UF");
    }

    // ---- máquina de estados: todas as combinações (de, para) ----

    /** Cada destino tem o seu método; o teste exercita todos pelo mesmo caminho do domínio. */
    private static final Map<StatusPedido, BiConsumer<Pedido, Instant>> ACOES = Map.of(
            StatusPedido.PAGO, Pedido::marcarComoPago,
            StatusPedido.EM_SEPARACAO, Pedido::iniciarSeparacao,
            StatusPedido.ENVIADO, (p, t) -> p.enviar("BR123456789", t),
            StatusPedido.ENTREGUE, Pedido::entregar,
            StatusPedido.CANCELADO, Pedido::cancelar);

    /** O fluxo esperado, escrito à mão e independente do enum, para o teste não repetir a implementação. */
    private static boolean esperadoPermitido(StatusPedido de, StatusPedido para) {
        return switch (de) {
            case AGUARDANDO_PAGAMENTO -> para == StatusPedido.PAGO || para == StatusPedido.CANCELADO;
            case PAGO -> para == StatusPedido.EM_SEPARACAO || para == StatusPedido.CANCELADO;
            case EM_SEPARACAO -> para == StatusPedido.ENVIADO || para == StatusPedido.CANCELADO;
            case ENVIADO -> para == StatusPedido.ENTREGUE;
            case ENTREGUE, CANCELADO -> false;
        };
    }

    static Stream<Arguments> transicoesValidas() {
        return combinacoes(true);
    }

    static Stream<Arguments> transicoesInvalidas() {
        return combinacoes(false);
    }

    /** AGUARDANDO_PAGAMENTO não é destino de ninguém (não existe método para ele); as demais combinações entram. */
    private static Stream<Arguments> combinacoes(boolean permitidas) {
        List<Arguments> todas = new ArrayList<>();
        for (StatusPedido de : StatusPedido.values()) {
            for (StatusPedido para : ACOES.keySet()) {
                if (esperadoPermitido(de, para) == permitidas) {
                    todas.add(Arguments.of(de, para));
                }
            }
        }
        return todas.stream();
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("transicoesValidas")
    void aplicaTransicaoValidaERegistraEvento(StatusPedido de, StatusPedido para) {
        Pedido pedido = noStatus(de);

        ACOES.get(para).accept(pedido, T1);

        assertThat(pedido.status()).isEqualTo(para);
        assertThat(pedido.atualizadoEm()).isEqualTo(T1);
        assertThat(pedido.eventosPendentes()).singleElement().isInstanceOfSatisfying(PedidoStatusAlterado.class, evento -> {
            assertThat(evento.de()).isEqualTo(de.name());
            assertThat(evento.para()).isEqualTo(para.name());
            assertThat(evento.ocorridoEm()).isEqualTo(T1);
        });
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("transicoesInvalidas")
    void recusaTransicaoInvalidaSemMudarNada(StatusPedido de, StatusPedido para) {
        Pedido pedido = noStatus(de);

        assertThatThrownBy(() -> ACOES.get(para).accept(pedido, T1))
                .isInstanceOfSatisfying(TransicaoDeStatusInvalida.class, e -> {
                    assertThat(e.de()).isEqualTo(de);
                    assertThat(e.para()).isEqualTo(para);
                });

        assertThat(pedido.status()).isEqualTo(de);
        assertThat(pedido.atualizadoEm()).isEqualTo(T0);
        assertThat(pedido.eventosPendentes()).isEmpty();
    }

    @Test
    void oEnumConcordaComOFluxoEscritoNoTeste() {
        for (StatusPedido de : StatusPedido.values()) {
            for (StatusPedido para : StatusPedido.values()) {
                boolean esperado = para != StatusPedido.AGUARDANDO_PAGAMENTO && esperadoPermitido(de, para);
                assertThat(de.podeIrPara(para)).as(de + " → " + para).isEqualTo(esperado);
            }
        }
    }

    @Test
    void statusFinaisNaoTemSaida() {
        assertThat(StatusPedido.ENTREGUE.terminal()).isTrue();
        assertThat(StatusPedido.CANCELADO.terminal()).isTrue();
        assertThat(StatusPedido.ENVIADO.terminal()).isFalse();
    }

    @Test
    void oHistoricoGuardaCadaStatusComAHoraEmQueComecou() {
        Pedido pedido = novo();
        assertThat(pedido.historico()).containsExactly(new MudancaDeStatus(StatusPedido.AGUARDANDO_PAGAMENTO, T0));

        pedido.marcarComoPago(new PagamentoDoPedido("CARTAO", 3, "1112"), T1);
        assertThatThrownBy(() -> pedido.entregar(T1.plusSeconds(60))).isInstanceOf(TransicaoDeStatusInvalida.class);

        assertThat(pedido.historico()).containsExactly(new MudancaDeStatus(StatusPedido.AGUARDANDO_PAGAMENTO, T0),
                new MudancaDeStatus(StatusPedido.PAGO, T1));
        assertThat(pedido.pagamento()).isEqualTo(new PagamentoDoPedido("CARTAO", 3, "1112"));
    }

    @Test
    void percorreOFluxoFelizAteEntregue() {
        Pedido pedido = novo();
        pedido.limparEventos();

        pedido.marcarComoPago(T1);
        pedido.iniciarSeparacao(T1);
        pedido.enviar("BR123456789", T1);
        pedido.entregar(T1);

        assertThat(pedido.status()).isEqualTo(StatusPedido.ENTREGUE);
        assertThat(pedido.eventosPendentes()).extracting(e -> e.tipo())
                .containsExactly("pedido.pago", "pedido.em-separacao", "pedido.enviado", "pedido.entregue");
    }

    // ---- código de rastreio ----

    @Test
    void envioGuardaOCodigoDeRastreioSemEspacos() {
        Pedido pedido = noStatus(StatusPedido.EM_SEPARACAO);
        assertThat(pedido.codigoRastreio()).isNull();

        pedido.enviar("  BR123456789  ", T1);

        assertThat(pedido.codigoRastreio()).isEqualTo("BR123456789");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    @org.junit.jupiter.params.provider.ValueSource(strings = {"   "})
    void envioSemCodigoDeRastreioEhRecusado(String codigo) {
        Pedido pedido = noStatus(StatusPedido.EM_SEPARACAO);

        assertThatThrownBy(() -> pedido.enviar(codigo, T1))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("rastreio");
        assertThat(pedido.status()).isEqualTo(StatusPedido.EM_SEPARACAO);
        assertThat(pedido.eventosPendentes()).isEmpty();
    }

    @Test
    void codigoDeRastreioTemTamanhoMaximo() {
        Pedido pedido = noStatus(StatusPedido.EM_SEPARACAO);

        assertThatThrownBy(() -> pedido.enviar("X".repeat(Pedido.TAMANHO_MAXIMO_RASTREIO + 1), T1))
                .isInstanceOf(RegraDeNegocioException.class);
        pedido.enviar("X".repeat(Pedido.TAMANHO_MAXIMO_RASTREIO), T1);
        assertThat(pedido.status()).isEqualTo(StatusPedido.ENVIADO);
    }

    @Test
    void envioForaDeOrdemNaoGravaOCodigo() {
        Pedido pedido = noStatus(StatusPedido.PAGO);

        assertThatThrownBy(() -> pedido.enviar("BR123456789", T1)).isInstanceOf(TransicaoDeStatusInvalida.class);
        assertThat(pedido.codigoRastreio()).isNull();
    }
}
