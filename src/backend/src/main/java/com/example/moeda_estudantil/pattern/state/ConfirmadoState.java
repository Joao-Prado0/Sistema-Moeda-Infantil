package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

public class ConfirmadoState implements CupomState {

    @Override
    public StatusCupom getStatus() {
        return StatusCupom.CONFIRMADO;
    }

    @Override
    public void disponibilizar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom já foi utilizado/confirmado e não pode retornar a estados anteriores.");
    }

    @Override
    public void confirmar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom já foi utilizado em " + cupom.getDataResgate() + ".");
    }

    @Override
    public void cancelar(Cupom cupom) {
        throw new RegraNegocioException("Não é possível cancelar um cupom que já foi utilizado/confirmado.");
    }

    @Override
    public void expirar(Cupom cupom) {
        throw new RegraNegocioException("Um cupom já utilizado/confirmado não pode expirar.");
    }
}
