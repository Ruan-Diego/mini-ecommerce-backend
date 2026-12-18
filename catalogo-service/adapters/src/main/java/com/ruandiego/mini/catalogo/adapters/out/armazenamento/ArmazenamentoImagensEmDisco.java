package com.ruandiego.mini.catalogo.adapters.out.armazenamento;

import com.ruandiego.mini.catalogo.application.ArquivoImagem;
import com.ruandiego.mini.catalogo.application.port.out.ArmazenamentoImagens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Adapter real do ArmazenamentoImagens: grava no disco local, com nome aleatório (UUID + extensão do tipo
 * detectado), então o nome enviado pelo navegador nunca vira caminho de arquivo. Bom para desenvolvimento e
 * para uma instância só; com várias réplicas, troque por um adapter de S3/MinIO sem mexer no resto.
 *
 * Disco não participa da transação do banco: se ela for desfeita depois da gravação, sobraria um arquivo que nenhum
 * produto usa. Por isso o adapter se inscreve no fim da transação e apaga o arquivo quando ela não confirma. Fica
 * aqui, e não no use case, porque "transação" e "arquivo" são detalhes de infraestrutura.
 */
@Component
public class ArmazenamentoImagensEmDisco implements ArmazenamentoImagens {

    private static final Logger LOG = LoggerFactory.getLogger(ArmazenamentoImagensEmDisco.class);
    private static final Pattern NOME_SIMPLES = Pattern.compile("[A-Za-z0-9-]+\\.[a-z]+");

    private final Path diretorio;
    private final String urlPublica;

    ArmazenamentoImagensEmDisco(@Value("${catalogo.imagens.diretorio:./dados/imagens}") String diretorio,
                                @Value("${catalogo.imagens.url-publica}") String urlPublica) {
        this.diretorio = Path.of(diretorio).toAbsolutePath().normalize();
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    @Override
    public String guardar(ArquivoImagem arquivo) {
        String nome = UUID.randomUUID() + "." + arquivo.tipo().extensao();
        apagarSeATransacaoForDesfeita(diretorio.resolve(nome));
        try {
            Files.createDirectories(diretorio);
            // CREATE_NEW: se por acaso o nome já existir, falha em vez de sobrescrever a imagem de outro produto.
            Files.write(diretorio.resolve(nome), arquivo.conteudo(), StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException("não foi possível gravar a imagem em " + diretorio, e);
        }
        return urlPublica + "/" + nome;
    }

    @Override
    public void descartar(String url) {
        Path arquivo = arquivoDaUrl(url);
        if (arquivo == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            apagar(arquivo, "fora de transação");
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                apagar(arquivo, "depois do commit");
            }
        });
    }

    /**
     * Só aceita "url-publica/nome" com um nome simples, como os que o guardar cria: uma URL com "../" nunca vira
     * caminho fora da pasta, e uma URL de outro site nunca apaga arquivo daqui.
     */
    private Path arquivoDaUrl(String url) {
        String prefixo = urlPublica + "/";
        if (url == null || !url.startsWith(prefixo)) {
            return null;
        }
        String nome = url.substring(prefixo.length());
        return NOME_SIMPLES.matcher(nome).matches() ? diretorio.resolve(nome) : null;
    }

    private static void apagar(Path arquivo, String quando) {
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException e) {
            LOG.warn("a imagem {} não pôde ser apagada ({})", arquivo, quando, e);
        }
    }

    private static void apagarSeATransacaoForDesfeita(Path arquivo) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // STATUS_UNKNOWN (a conexão caiu no commit) mantém o arquivo: órfão é melhor do que imagem quebrada.
                if (status == STATUS_ROLLED_BACK) {
                    apagar(arquivo, "a transação foi desfeita");
                }
            }
        });
    }

    Path diretorio() {
        return diretorio;
    }
}
