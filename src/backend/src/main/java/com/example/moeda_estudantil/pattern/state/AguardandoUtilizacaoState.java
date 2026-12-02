package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

import java.time.LocalDateTime;

public class AguardandoUtilizacaoState implements CupomState {

    @Override
    public StatusCupom getStatus() {
        return StatusCupom.AGUARDANDO_UTILIZACAO;
    }

    @Override
    public void disponibilizar(Cupom cupom) {
        throw new RegraNegocioException("O cupom já foi gerado e está aguardando utilização.");
    }

    @Override
    public void confirmar(Cupom cupom) {
        if (cupom.getDataExpiracao() != null && cupom.getDataExpiracao().isBefore(LocalDateTime.now())) {
            cupom.setStatus(StatusCupom.EXPIRADO);
            throw new RegraNegocioException("Este cupom expirou em " + cupom.getDataExpiracao() + " e não pode ser utilizado.");
        }
        cupom.setStatus(StatusCupom.UTILIZADO);
        cupom.setDataConfirmacao(LocalDateTime.now());
    }

    @Override
    public void cancelar(Cupom cupom) {
        cupom.setStatus(StatusCupom.CANCELADO);
    }

    @Override
    public void expirar(Cupom cupom) {
        cupom.setStatus(StatusCupom.EXPIRADO);
    }
}
