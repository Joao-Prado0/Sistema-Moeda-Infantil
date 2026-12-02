package com.example.moeda_estudantil.pattern;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.pattern.singleton.ConfiguracaoSistema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Padrão Singleton - ConfiguracaoSistema")
class ConfiguracaoSistemaSingletonTest {

    @AfterEach
    void tearDown() {
        ConfiguracaoSistema.getInstance().resetarPadroes();
    }

    @Test
    @DisplayName("Deve retornar sempre a mesma instância compartilhada")
    void deveRetornarInstanciaUnica() {
        ConfiguracaoSistema instanciaA = ConfiguracaoSistema.getInstance();
        ConfiguracaoSistema instanciaB = ConfiguracaoSistema.getInstance();

        assertThat(instanciaA).isSameAs(instanciaB);
    }

    @Test
    @DisplayName("Atualizações na instância devem refletir globalmente em todos os módulos")
    void deveCompartilharAlteracoesGlobalmente() {
        ConfiguracaoSistema config1 = ConfiguracaoSistema.getInstance();
        config1.atualizarConfiguracoes(1500.0, 45, 500.0, 80.0);

        ConfiguracaoSistema config2 = ConfiguracaoSistema.getInstance();
        assertThat(config2.getCreditoSemestralProfessor()).isEqualTo(1500.0);
        assertThat(config2.getPrazoValidadeCupomDias()).isEqualTo(45);
        assertThat(config2.getLimiteMoedasPorEnvio()).isEqualTo(500.0);
        assertThat(config2.getPercentualMaximoBeneficio()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("Deve rejeitar valores inválidos de configuração")
    void deveValidarValoresNegativosOuZero() {
        ConfiguracaoSistema config = ConfiguracaoSistema.getInstance();

        assertThatThrownBy(() -> config.atualizarConfiguracoes(0.0, null, null, null))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> config.atualizarConfiguracoes(null, -5, null, null))
                .isInstanceOf(RegraNegocioException.class);
    }
}
