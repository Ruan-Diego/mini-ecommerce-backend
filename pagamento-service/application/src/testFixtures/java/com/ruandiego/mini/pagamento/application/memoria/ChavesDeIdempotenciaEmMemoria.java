package com.ruandiego.mini.pagamento.application.memoria;

import com.ruandiego.mini.pagamento.application.port.out.ChavesDeIdempotencia;
import com.ruandiego.mini.pagamento.domain.model.ClienteId;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Adapter em memória: um mapa de (cliente, chave) para o recurso que ela criou. Não desfaz nada em caso de erro. */
public class ChavesDeIdempotenciaEmMemoria implements ChavesDeIdempotencia {

    private final Map<String, Registro> donos = new ConcurrentHashMap<>();

    @Override
    public Registro reservar(ClienteId cliente, String chave, UUID recurso, String impressao) {
        Registro novo = new Registro(recurso, impressao);
        Registro anterior = donos.putIfAbsent(cliente.valor() + "|" + chave, novo);
        return anterior == null ? novo : anterior;
    }

    public void limpar() {
        donos.clear();
    }
}
