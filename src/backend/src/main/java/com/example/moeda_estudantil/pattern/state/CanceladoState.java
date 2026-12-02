package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

public class CanceladoState implements CupomState {

    @Override
    public StatusCupom getStatus() {
        return StatusCupom.CANCELADO;
    }

    @Override
    public void disponibilizar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom está cancelado e não pode ser disponibilizado.");
    }

    @Override
    public void confirmar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom está cancelado e não pode ser conferido.");
    }

    @Override
    public void cancelar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom já está cancelado.");
    }

    @Override
    public void expirar(Cupom cupom) {
        throw new RegraNegocioException("Um cupom cancelado não pode expirar.");
    }
}
