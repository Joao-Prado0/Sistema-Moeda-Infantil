package com.example.moeda_estudantil.dto;

import com.example.moeda_estudantil.model.enums.StatusTransacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OperacaoHistoricoDTO {
    private Long id;
    private LocalDateTime dataHora;
    private TipoTransacao tipo;
    private StatusTransacao status;
    private Double quantidadeMoedas;
    private String motivo;
    private Long transacaoOrigemId;
    private String alunoNome;
    private String professorNome;
}
