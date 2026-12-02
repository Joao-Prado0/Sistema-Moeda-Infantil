package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

/**
 * Interface do padrão GoF State para o ciclo de vida do Cupom/Resgate.
 * Cada estado concreto encapsula suas regras de transição válidas,
 * evitando estruturas condicionais extensas nos serviços.
 */
public interface CupomState {

    StatusCupom getStatus();

    void disponibilizar(Cupom cupom);

    void confirmar(Cupom cupom);

    void cancelar(Cupom cupom);

    void expirar(Cupom cupom);
}
