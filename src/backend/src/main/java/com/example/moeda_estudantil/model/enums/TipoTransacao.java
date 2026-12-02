package com.example.moeda_estudantil.model.enums;

public enum TipoTransacao {
    BONIFICACAO,
    RESGATE_VANTAGEM,
    CREDITO_SEMESTRAL,
    /** Envio de moedas de professor para aluno. */
    ENVIO,
    /** Operação compensatória gerada por estorno administrativo. */
    ESTORNO
}
