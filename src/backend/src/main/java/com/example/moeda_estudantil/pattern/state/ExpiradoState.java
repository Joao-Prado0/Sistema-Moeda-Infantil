package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

public class ExpiradoState implements CupomState {

    @Override
    public StatusCupom getStatus() {
        return StatusCupom.EXPIRADO;
    }

    @Override
    public void disponibilizar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom expirou e não pode ser reativado.");
    }

    @Override
    public void confirmar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom expirou e não pode ser utilizado.");
    }

    @Override
    public void cancelar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom já expirou e não pode ser cancelado.");
    }

    @Override
    public void expirar(Cupom cupom) {
        throw new RegraNegocioException("Este cupom já está expirado.");
    }
}
