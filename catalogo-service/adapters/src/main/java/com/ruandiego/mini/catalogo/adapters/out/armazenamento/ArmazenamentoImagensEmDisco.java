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

    private static void apagarSeATransacaoForDesfeita(Path arquivo) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // STATUS_UNKNOWN (a conexão caiu no commit) mantém o arquivo: órfão é melhor do que imagem quebrada.
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    Files.deleteIfExists(arquivo);
                } catch (IOException e) {
                    LOG.warn("a transação foi desfeita, mas a imagem {} não pôde ser apagada", arquivo, e);
                }
            }
        });
    }

    Path diretorio() {
        return diretorio;
    }
}
