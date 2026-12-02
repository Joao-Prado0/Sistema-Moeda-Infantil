package com.example.moeda_estudantil.pattern.command;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Aluno;
import com.example.moeda_estudantil.model.Professor;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.enums.StatusTransacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.ProfessorRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;

import java.time.LocalDateTime;

/**
 * Comando concreto para envio de moedas (Professor -> Aluno) e seu estorno compensatório.
 */
public class EnviarMoedasCommand implements OperacaoCommand {

    private final ProfessorRepository professorRepository;
    private final AlunoRepository alunoRepository;
    private final TransacaoRepository transacaoRepository;
    private final Transacao transacaoOriginal;

    public EnviarMoedasCommand(ProfessorRepository professorRepository,
                               AlunoRepository alunoRepository,
                               TransacaoRepository transacaoRepository,
                               Transacao transacaoOriginal) {
        this.professorRepository = professorRepository;
        this.alunoRepository = alunoRepository;
        this.transacaoRepository = transacaoRepository;
        this.transacaoOriginal = transacaoOriginal;
    }

    @Override
    public Transacao executar() {
        return transacaoOriginal;
    }

    @Override
    public Transacao estornar(String motivoEstorno) {
        if (transacaoOriginal.getStatus() == StatusTransacao.ESTORNADA) {
            throw new RegraNegocioException("Esta transação já foi estornada anteriormente.");
        }
        if (transacaoOriginal.getStatus() == StatusTransacao.CANCELADA) {
            throw new RegraNegocioException("Transações canceladas não podem ser estornadas.");
        }

        Aluno aluno = transacaoOriginal.getAluno();
        Professor professor = transacaoOriginal.getProfessor();
        double valor = transacaoOriginal.getQuantidadeMoedas();

        if (aluno != null) {
            if (aluno.getSaldo() < valor) {
                throw new RegraNegocioException(
                        "Não é possível estornar: o aluno não possui saldo suficiente (" +
                        aluno.getSaldo() + " < " + valor + ").");
            }
            aluno.setSaldo(aluno.getSaldo() - valor);
            alunoRepository.save(aluno);
        }

        if (professor != null) {
            professor.setSaldo(professor.getSaldo() + valor);
            professorRepository.save(professor);
        }

        transacaoOriginal.setStatus(StatusTransacao.ESTORNADA);
        transacaoRepository.save(transacaoOriginal);

        String motivo = (motivoEstorno != null && !motivoEstorno.isBlank())
                ? "Estorno (#" + transacaoOriginal.getId() + "): " + motivoEstorno
                : "Estorno administrativo da transação #" + transacaoOriginal.getId();

        Transacao compensatoria = Transacao.builder()
                .quantidadeMoedas(valor)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.ESTORNO)
                .status(StatusTransacao.EFETIVADA)
                .transacaoOrigemId(transacaoOriginal.getId())
                .motivo(motivo)
                .aluno(aluno)
                .professor(professor)
                .build();

        return transacaoRepository.save(compensatoria);
    }

    @Override
    public void cancelar(String motivoCancelamento) {
        if (transacaoOriginal.getStatus() != StatusTransacao.PENDENTE) {
            throw new RegraNegocioException("Apenas operações pendentes podem ser canceladas. Use estorno para operações efetivadas.");
        }
        transacaoOriginal.setStatus(StatusTransacao.CANCELADA);
        if (motivoCancelamento != null && !motivoCancelamento.isBlank()) {
            transacaoOriginal.setMotivo(transacaoOriginal.getMotivo() + " [Cancelada: " + motivoCancelamento + "]");
        }
        transacaoRepository.save(transacaoOriginal);
    }
}
