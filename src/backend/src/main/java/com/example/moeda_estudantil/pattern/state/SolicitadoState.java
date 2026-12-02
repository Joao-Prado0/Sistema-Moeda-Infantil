package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

public class SolicitadoState implements CupomState {

    @Override
    public StatusCupom getStatus() {
        return StatusCupom.SOLICITADO;
    }

    @Override
    public void disponibilizar(Cupom cupom) {
        cupom.setStatus(StatusCupom.AGUARDANDO_UTILIZACAO);
    }

    @Override
    public void confirmar(Cupom cupom) {
        throw new RegraNegocioException("Um resgate apenas solicitado ainda não foi disponibilizado para confirmação.");
    }

    @Override
    public void cancelar(Cupom cupom) {
        cupom.setStatus(StatusCupom.CANCELADO);
    }

    @Override
    public void expirar(Cupom cupom) {
        throw new RegraNegocioException("Um resgate apenas solicitado não pode expirar antes de ser disponibilizado.");
    }
}
