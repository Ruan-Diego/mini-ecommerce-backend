package com.ruandiego.mini.pagamento.adapters.in.web;

/** Lê o cabeçalho `Idempotency-Key`. É opcional: sem ele, cada requisição cria um recurso novo. */
final class ChaveDeIdempotencia {

    static final String CABECALHO = "Idempotency-Key";

    private ChaveDeIdempotencia() {
    }

    static String ler(String cabecalho) {
        if (cabecalho == null || cabecalho.isBlank()) {
            return null;
        }
        String chave = cabecalho.strip();
        if (!chave.matches("[\\x21-\\x7E]{1,100}")) {
            throw new RequisicaoInvalidaException(CABECALHO + " deve ter até 100 caracteres, sem espaços nem acentos");
        }
        return chave;
    }
}
