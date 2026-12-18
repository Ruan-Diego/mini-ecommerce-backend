package com.ruandiego.mini.catalogo.domain;

/**
 * Uma regra do catálogo foi violada (ex.: preço zero, SKU mal formado).
 * O domínio só lança; quem traduz para HTTP 422 é o adapter REST.
 */
public class RegraDeNegocioException extends RuntimeException {

    private final String campo;

    public RegraDeNegocioException(String mensagem) {
        this(null, mensagem);
    }

    /** @param campo o atributo do agregado que violou a regra (ex.: "preco"), para a tela apontar o lugar certo */
    public RegraDeNegocioException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    /** Nulo quando a regra não é de um atributo só. */
    public String campo() {
        return campo;
    }
}
