package com.ruandiego.mini.pedido.application.memoria;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.port.out.CupomConsulta;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Adapter em memória do CupomConsulta: cada cupom cadastrado desconta um valor fixo, qualquer que seja o subtotal. */
public class CupomConsultaEmMemoria implements CupomConsulta {

    private final Map<String, Dinheiro> descontos = new HashMap<>();

    public void cadastrar(String codigo, Dinheiro desconto) {
        descontos.put(codigo, desconto);
    }

    public void limpar() {
        descontos.clear();
    }

    @Override
    public Optional<Dinheiro> desconto(String codigo, Dinheiro subtotal) {
        return Optional.ofNullable(descontos.get(codigo));
    }
}
