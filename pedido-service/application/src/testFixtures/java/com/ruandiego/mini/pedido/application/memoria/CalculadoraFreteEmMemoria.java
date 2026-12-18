package com.ruandiego.mini.pedido.application.memoria;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.application.port.out.CalculadoraFrete;
import com.ruandiego.mini.pedido.domain.model.Frete;
import com.ruandiego.mini.pedido.domain.model.Volume;

import java.util.List;

/** Calculadora para testes: duas opções fixas, sem regra de CEP nem de subtotal. Guarda os volumes que recebeu. */
public class CalculadoraFreteEmMemoria implements CalculadoraFrete {

    private List<Volume> ultimosVolumes = List.of();

    public List<Volume> ultimosVolumes() {
        return ultimosVolumes;
    }

    @Override
    public List<Frete> cotar(String cep, Dinheiro subtotal, List<Volume> volumes) {
        ultimosVolumes = List.copyOf(volumes);
        return List.of(
                new Frete("padrao", "Padrão", Dinheiro.de("19.90"), 7),
                new Frete("expresso", "Expresso", Dinheiro.de("34.90"), 3));
    }
}
