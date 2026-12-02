package com.example.moeda_estudantil.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfiguracaoSistemaDTO {
    private Double creditoSemestralProfessor;
    private Integer prazoValidadeCupomDias;
    private Double limiteMoedasPorEnvio;
    private Double percentualMaximoBeneficio;
}
