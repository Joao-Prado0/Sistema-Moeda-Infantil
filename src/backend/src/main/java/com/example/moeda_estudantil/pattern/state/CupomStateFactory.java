package com.example.moeda_estudantil.pattern.state;

import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;

/**
 * Resolve o objeto {@link CupomState} correspondente ao {@link StatusCupom} atual do cupom.
 */
public final class CupomStateFactory {

    private CupomStateFactory() {
    }

    public static CupomState from(Cupom cupom) {
        StatusCupom status = cupom != null && cupom.getStatus() != null
                ? cupom.getStatus()
                : StatusCupom.SOLICITADO;

        return switch (status) {
            case SOLICITADO -> new SolicitadoState();
            case AGUARDANDO_UTILIZACAO, GERADO -> new AguardandoUtilizacaoState();
            case CONFIRMADO, UTILIZADO -> new ConfirmadoState();
            case CANCELADO -> new CanceladoState();
            case EXPIRADO -> new ExpiradoState();
        };
    }
}
