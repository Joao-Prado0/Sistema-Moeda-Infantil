package com.example.moeda_estudantil.pattern;

import com.example.moeda_estudantil.dto.OperacaoHistoricoDTO;
import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Aluno;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.Professor;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.enums.StatusCupom;
import com.example.moeda_estudantil.model.enums.StatusTransacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.CupomRepository;
import com.example.moeda_estudantil.repository.ProfessorRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;
import com.example.moeda_estudantil.service.OperacaoHistoricoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Padrão Command - Histórico, Cancelamento e Estorno Compensatório")
class OperacaoCommandTest {

    @Mock
    private TransacaoRepository transacaoRepository;

    @Mock
    private AlunoRepository alunoRepository;

    @Mock
    private ProfessorRepository professorRepository;

    @Mock
    private CupomRepository cupomRepository;

    @InjectMocks
    private OperacaoHistoricoService service;

    @Test
    @DisplayName("Deve estornar envio de moedas gerando transação compensatória sem apagar a original")
    void deveEstornarEnvioComTransacaoCompensatoria() {
        Professor professor = new Professor();
        professor.setId(1L);
        professor.setNome("Prof. João");
        professor.setSaldo(800.0);

        Aluno aluno = new Aluno();
        aluno.setId(2L);
        aluno.setNome("Maria");
        aluno.setSaldo(200.0);

        Transacao original = Transacao.builder()
                .id(10L)
                .quantidadeMoedas(200.0)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.BONIFICACAO)
                .status(StatusTransacao.EFETIVADA)
                .motivo("Participação em aula")
                .aluno(aluno)
                .professor(professor)
                .build();

        when(transacaoRepository.findById(10L)).thenReturn(Optional.of(original));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> {
            Transacao t = inv.getArgument(0);
            if (t.getId() == null) t.setId(11L);
            return t;
        });

        OperacaoHistoricoDTO compensatoria = service.executarEstorno(10L, "Lançamento duplicado");

        assertThat(original.getStatus()).isEqualTo(StatusTransacao.ESTORNADA);
        assertThat(aluno.getSaldo()).isEqualTo(0.0);
        assertThat(professor.getSaldo()).isEqualTo(1000.0);
        assertThat(compensatoria.getTipo()).isEqualTo(TipoTransacao.ESTORNO);
        assertThat(compensatoria.getTransacaoOrigemId()).isEqualTo(10L);

        verify(alunoRepository).save(aluno);
        verify(professorRepository).save(professor);
    }

    @Test
    @DisplayName("Deve estornar resgate devolvendo moedas ao aluno e cancelando cupom via State")
    void deveEstornarResgateECancelarCupom() {
        Aluno aluno = new Aluno();
        aluno.setId(2L);
        aluno.setNome("Maria");
        aluno.setSaldo(300.0);

        Transacao resgate = Transacao.builder()
                .id(20L)
                .quantidadeMoedas(150.0)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.RESGATE_VANTAGEM)
                .status(StatusTransacao.EFETIVADA)
                .motivo("Resgate: Caderno")
                .aluno(aluno)
                .build();

        Cupom cupom = Cupom.builder()
                .id(30L)
                .codigo(UUID.randomUUID())
                .status(StatusCupom.GERADO)
                .aluno(aluno)
                .transacao(resgate)
                .build();

        when(transacaoRepository.findById(20L)).thenReturn(Optional.of(resgate));
        when(cupomRepository.findByTransacaoId(20L)).thenReturn(Optional.of(cupom));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(inv -> inv.getArgument(0));

        OperacaoHistoricoDTO compensatoria = service.executarEstorno(20L, "Solicitação do aluno");

        assertThat(aluno.getSaldo()).isEqualTo(450.0);
        assertThat(cupom.getStatus()).isEqualTo(StatusCupom.CANCELADO);
        assertThat(resgate.getStatus()).isEqualTo(StatusTransacao.ESTORNADA);
        assertThat(compensatoria.getTipo()).isEqualTo(TipoTransacao.ESTORNO);
    }

    @Test
    @DisplayName("Não deve permitir cancelar operação já efetivada")
    void naoDeveCancelarOperacaoEfetivada() {
        Transacao efetivada = Transacao.builder()
                .id(40L)
                .quantidadeMoedas(100.0)
                .tipo(TipoTransacao.BONIFICACAO)
                .status(StatusTransacao.EFETIVADA)
                .build();

        when(transacaoRepository.findById(40L)).thenReturn(Optional.of(efetivada));

        assertThatThrownBy(() -> service.solicitarCancelamento(40L, "Teste"))
                .isInstanceOf(RegraNegocioException.class);
    }
}
