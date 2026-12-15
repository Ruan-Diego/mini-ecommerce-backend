package com.ruandiego.mini.pagamento.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.Collectors;

/**
 * "Impressão digital" de uma requisição: o mesmo conteúdo dá sempre o mesmo texto curto. Guarda-se a impressão, e
 * não o conteúdo, para saber se uma `Idempotency-Key` repetida veio com a mesma compra ou com outra.
 */
public final class Impressao {

    private static final String SEPARADOR = "\u001F";

    private Impressao() {
    }

    public static String de(Object... partes) {
        String texto = Arrays.stream(partes).map(String::valueOf).collect(Collectors.joining(SEPARADOR));
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("toda JVM traz SHA-256", e);
        }
    }
}
