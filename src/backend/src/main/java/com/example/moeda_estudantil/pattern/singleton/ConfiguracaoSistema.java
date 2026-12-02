package com.example.moeda_estudantil.pattern.singleton;

import com.example.moeda_estudantil.exception.RegraNegocioException;

/**
 * Padrão GoF Singleton (thread-safe via Bill Pugh Holder).
 * Centraliza as configurações globais do Sistema de Moeda Estudantil,
 * garantindo que todos os módulos compartilhem uma única instância consistente.
 */
public final class ConfiguracaoSistema {

    public static final double CREDITO_SEMESTRAL_PADRAO = 1000.0;
    public static final int PRAZO_VALIDADE_CUPOM_DIAS_PADRAO = 30;
    public static final double LIMITE_MOEDAS_POR_ENVIO_PADRAO = 1000.0;
    public static final double PERCENTUAL_MAXIMO_BENEFICIO_PADRAO = 100.0;

    private volatile double creditoSemestralProfessor;
    private volatile int prazoValidadeCupomDias;
    private volatile double limiteMoedasPorEnvio;
    private volatile double percentualMaximoBeneficio;

    private ConfiguracaoSistema() {
        this.creditoSemestralProfessor = CREDITO_SEMESTRAL_PADRAO;
        this.prazoValidadeCupomDias = PRAZO_VALIDADE_CUPOM_DIAS_PADRAO;
        this.limiteMoedasPorEnvio = LIMITE_MOEDAS_POR_ENVIO_PADRAO;
        this.percentualMaximoBeneficio = PERCENTUAL_MAXIMO_BENEFICIO_PADRAO;
    }

    private static class Holder {
        private static final ConfiguracaoSistema INSTANCE = new ConfiguracaoSistema();
    }

    public static ConfiguracaoSistema getInstance() {
        return Holder.INSTANCE;
    }

    public synchronized void atualizarConfiguracoes(Double creditoSemestralProfessor,
                                                      Integer prazoValidadeCupomDias,
                                                      Double limiteMoedasPorEnvio,
                                                      Double percentualMaximoBeneficio) {
        if (creditoSemestralProfessor != null) {
            if (creditoSemestralProfessor <= 0) {
                throw new RegraNegocioException("O crédito semestral do professor deve ser maior que zero.");
            }
            this.creditoSemestralProfessor = creditoSemestralProfessor;
        }
        if (prazoValidadeCupomDias != null) {
            if (prazoValidadeCupomDias <= 0) {
                throw new RegraNegocioException("O prazo de validade do cupom deve ser de pelo menos 1 dia.");
            }
            this.prazoValidadeCupomDias = prazoValidadeCupomDias;
        }
        if (limiteMoedasPorEnvio != null) {
            if (limiteMoedasPorEnvio <= 0) {
                throw new RegraNegocioException("O limite de moedas por envio deve ser maior que zero.");
            }
            this.limiteMoedasPorEnvio = limiteMoedasPorEnvio;
        }
        if (percentualMaximoBeneficio != null) {
            if (percentualMaximoBeneficio <= 0 || percentualMaximoBeneficio > 100) {
                throw new RegraNegocioException("O percentual máximo de benefício deve estar entre 1 e 100.");
            }
            this.percentualMaximoBeneficio = percentualMaximoBeneficio;
        }
    }

    public synchronized void resetarPadroes() {
        this.creditoSemestralProfessor = CREDITO_SEMESTRAL_PADRAO;
        this.prazoValidadeCupomDias = PRAZO_VALIDADE_CUPOM_DIAS_PADRAO;
        this.limiteMoedasPorEnvio = LIMITE_MOEDAS_POR_ENVIO_PADRAO;
        this.percentualMaximoBeneficio = PERCENTUAL_MAXIMO_BENEFICIO_PADRAO;
    }

    public double getCreditoSemestralProfessor() {
        return creditoSemestralProfessor;
    }

    public int getPrazoValidadeCupomDias() {
        return prazoValidadeCupomDias;
    }

    public double getLimiteMoedasPorEnvio() {
        return limiteMoedasPorEnvio;
    }

    public double getPercentualMaximoBeneficio() {
        return percentualMaximoBeneficio;
    }
}
