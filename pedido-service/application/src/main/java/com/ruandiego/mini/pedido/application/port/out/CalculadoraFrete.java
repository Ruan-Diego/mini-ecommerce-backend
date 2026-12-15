package com.ruandiego.mini.pedido.application.port.out;

import com.ruandiego.mini.kernel.Dinheiro;
import com.ruandiego.mini.pedido.domain.model.Frete;
import com.ruandiego.mini.pedido.domain.model.Volume;

import java.util.List;

/**
 * Port de saída do cálculo de frete. Hoje o adapter é fixo (FreteFixoAdapter); trocar por uma
 * transportadora real não muda o use case.
 */
public interface CalculadoraFrete {

    /**
     * Opções disponíveis para o CEP (8 dígitos), o subtotal dos itens e o que será enviado. Nunca vazia. Sem volumes
     * (quem cota não disse o que vai comprar), quem depende de tamanho usa um pacote padrão.
     */
    List<Frete> cotar(String cep, Dinheiro subtotal, List<Volume> volumes);
}
