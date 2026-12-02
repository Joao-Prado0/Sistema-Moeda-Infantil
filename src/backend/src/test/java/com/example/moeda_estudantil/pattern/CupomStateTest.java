package com.example.moeda_estudantil.pattern;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.enums.StatusCupom;
import com.example.moeda_estudantil.pattern.state.CupomStateFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Padrão State - Ciclo de Vida do Cupom")
class CupomStateTest {

    @Test
    @DisplayName("Deve transicionar de SOLICITADO para AGUARDANDO_UTILIZACAO e depois UTILIZADO")
    void deveSeguirCicloFeliz() {
        Cupom cupom = Cupom.builder()
                .codigo(UUID.randomUUID())
                .dataResgate(LocalDateTime.now())
                .dataExpiracao(LocalDateTime.now().plusDays(15))
                .status(StatusCupom.SOLICITADO)
                .build();

        CupomStateFactory.from(cupom).disponibilizar(cupom);
        assertThat(cupom.getStatus()).isEqualTo(StatusCupom.AGUARDANDO_UTILIZACAO);

        CupomStateFactory.from(cupom).confirmar(cupom);
        assertThat(cupom.getStatus()).isEqualTo(StatusCupom.UTILIZADO);
        assertThat(cupom.getDataConfirmacao()).isNotNull();
    }

    @Test
    @DisplayName("Não deve permitir que um cupom confirmado retorne a estados anteriores ou seja cancelado")
    void naoDevePermitirTransicoesAposConfirmado() {
        Cupom cupom = Cupom.builder()
                .codigo(UUID.randomUUID())
                .dataResgate(LocalDateTime.now())
                .status(StatusCupom.CONFIRMADO)
                .build();

        assertThatThrownBy(() -> CupomStateFactory.from(cupom).disponibilizar(cupom))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> CupomStateFactory.from(cupom).cancelar(cupom))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> CupomStateFactory.from(cupom).confirmar(cupom))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    @DisplayName("Deve marcar como EXPIRADO e bloquear confirmação quando dataExpiracao já passou")
    void deveExpirarQuandoPrazoVencer() {
        Cupom cupom = Cupom.builder()
                .codigo(UUID.randomUUID())
                .dataResgate(LocalDateTime.now().minusDays(40))
                .dataExpiracao(LocalDateTime.now().minusDays(1))
                .status(StatusCupom.AGUARDANDO_UTILIZACAO)
                .build();

        assertThatThrownBy(() -> CupomStateFactory.from(cupom).confirmar(cupom))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("expirou");

        assertThat(cupom.getStatus()).isEqualTo(StatusCupom.EXPIRADO);
    }
}
