package com.ruandiego.mini.catalogo.application.port.out;

import com.ruandiego.mini.catalogo.application.ArquivoImagem;

/**
 * Port de saída: onde os arquivos de imagem ficam guardados. O domínio só conhece a URL pública; se o arquivo
 * está em disco, num bucket S3 ou num CDN é decisão do adapter.
 */
public interface ArmazenamentoImagens {

    /**
     * Guarda o arquivo com um nome novo (nunca sobrescreve outro) e devolve a URL pública absoluta.
     * Quem implementa também desfaz: se a transação em que o arquivo foi guardado não confirmar, o arquivo some.
     */
    String guardar(ArquivoImagem arquivo);

    /**
     * Apaga o arquivo da URL quando ele é deste armazenamento; URL de fora (um CDN, outro site) é ignorada.
     * Quem implementa só apaga depois que a transação confirmar: se ela for desfeita, a imagem continua no produto
     * e o arquivo precisa continuar existindo.
     */
    void descartar(String url);
}
