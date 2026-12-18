package com.ruandiego.mini.catalogo.adapters.in.mensageria;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Contrato JSON do evento `estoque.disponibilidade-alterada` (publicado pelo estoque-service):
 * <pre>{"produtoId": "uuid", "emEstoque": true, "ocorridoEm": "2026-12-15T12:00:00.123456Z"}</pre>
 * Record próprio, e não o do domínio do estoque: os dois serviços só compartilham este JSON.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record DisponibilidadeAlteradaMensagem(String produtoId, Boolean emEstoque, String ocorridoEm) {
}
