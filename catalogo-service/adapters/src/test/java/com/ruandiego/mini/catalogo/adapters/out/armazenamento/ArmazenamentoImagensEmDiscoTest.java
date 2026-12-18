package com.ruandiego.mini.catalogo.adapters.out.armazenamento;

import com.ruandiego.mini.catalogo.application.ArquivoImagem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ArmazenamentoImagensEmDiscoTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @TempDir
    Path pasta;

    @Test
    void gravaComNomeAleatorioEDevolveAUrlPublica() throws Exception {
        Path destino = pasta.resolve("imagens"); // ainda não existe: o adapter cria
        ArmazenamentoImagensEmDisco disco = new ArmazenamentoImagensEmDisco(destino.toString(),
                "http://localhost:8080/api/catalogo/imagens/");

        String url = disco.guardar(ArquivoImagem.de(JPEG));
        String outra = disco.guardar(ArquivoImagem.de(JPEG));

        assertThat(url).matches("http://localhost:8080/api/catalogo/imagens/[0-9a-f-]{36}\\.jpg");
        assertThat(outra).isNotEqualTo(url);
        Path arquivo = destino.resolve(url.substring(url.lastIndexOf('/') + 1));
        assertThat(Files.readAllBytes(arquivo)).isEqualTo(JPEG);
        try (var arquivos = Files.list(destino)) {
            assertThat(arquivos).hasSize(2);
        }
    }

    @Test
    void transacaoDesfeitaApagaOArquivoEConfirmadaMantem() throws Exception {
        ArmazenamentoImagensEmDisco disco = new ArmazenamentoImagensEmDisco(pasta.toString(), "http://localhost/imagens");
        TransactionTemplate transacao = new TransactionTemplate(new TransacaoSemBanco());

        transacao.executeWithoutResult(status -> {
            disco.guardar(ArquivoImagem.de(JPEG));
            assertThat(pasta.toFile().list()).hasSize(1);
            status.setRollbackOnly();
        });
        assertThat(pasta.toFile().list()).isEmpty();

        transacao.executeWithoutResult(status -> disco.guardar(ArquivoImagem.de(JPEG)));
        assertThat(pasta.toFile().list()).hasSize(1);
    }

    @Test
    void descartarApagaSoDepoisDoCommit() {
        ArmazenamentoImagensEmDisco disco = new ArmazenamentoImagensEmDisco(pasta.toString(), "http://localhost/imagens");
        TransactionTemplate transacao = new TransactionTemplate(new TransacaoSemBanco());
        String url = disco.guardar(ArquivoImagem.de(JPEG));
        Path arquivo = pasta.resolve(url.substring(url.lastIndexOf('/') + 1));

        transacao.executeWithoutResult(status -> {
            disco.descartar(url);
            assertThat(arquivo).exists(); // ainda não: a transação pode ser desfeita
            status.setRollbackOnly();
        });
        assertThat(arquivo).exists();

        transacao.executeWithoutResult(status -> disco.descartar(url));
        assertThat(arquivo).doesNotExist();
    }

    @Test
    void descartarIgnoraUrlDeForaECaminhoParaForaDaPasta() throws Exception {
        Path imagens = pasta.resolve("imagens");
        ArmazenamentoImagensEmDisco disco = new ArmazenamentoImagensEmDisco(imagens.toString(), "http://localhost/imagens");
        String url = disco.guardar(ArquivoImagem.de(JPEG));
        String nome = url.substring(url.lastIndexOf('/') + 1);
        Path segredo = Files.writeString(pasta.resolve("segredo.jpg"), "não é imagem do catálogo");

        disco.descartar("https://cdn.mini.dev/imagens/" + nome);
        disco.descartar("http://localhost/imagens/../segredo.jpg");
        disco.descartar("http://localhost/imagens/");
        disco.descartar(null);

        assertThat(imagens.resolve(nome)).exists();
        assertThat(segredo).exists();
    }

    /** Gerente de transação que não fala com banco nenhum: só dispara os avisos de fim de transação. */
    private static class TransacaoSemBanco extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transacao, TransactionDefinition definicao) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
