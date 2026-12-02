package com.example.moeda_estudantil.pattern.command;

import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Aluno;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.enums.StatusTransacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.pattern.state.CupomStateFactory;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.CupomRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;

import java.time.LocalDateTime;

/**
 * Comando concreto para resgate de vantagem e seu estorno compensatório.
 * Utiliza o padrão State do {@link Cupom} para validar se o cupom ainda pode ser cancelado.
 */
public class ResgatarVantagemCommand implements OperacaoCommand {

    private final AlunoRepository alunoRepository;
    private final CupomRepository cupomRepository;
    private final TransacaoRepository transacaoRepository;
    private final Transacao transacaoOriginal;

    public ResgatarVantagemCommand(AlunoRepository alunoRepository,
                                   CupomRepository cupomRepository,
                                   TransacaoRepository transacaoRepository,
                                   Transacao transacaoOriginal) {
        this.alunoRepository = alunoRepository;
        this.cupomRepository = cupomRepository;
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
            throw new RegraNegocioException("Este resgate já foi estornado anteriormente.");
        }
        if (transacaoOriginal.getStatus() == StatusTransacao.CANCELADA) {
            throw new RegraNegocioException("Resgates cancelados não podem ser estornados.");
        }

        // Cancela o cupom vinculado respeitando a máquina de estados (State)
        Cupom cupom = cupomRepository.findByTransacaoId(transacaoOriginal.getId()).orElse(null);
        if (cupom != null) {
            CupomStateFactory.from(cupom).cancelar(cupom);
            cupomRepository.save(cupom);
        }

        Aluno aluno = transacaoOriginal.getAluno();
        double valor = transacaoOriginal.getQuantidadeMoedas();
        if (aluno != null) {
            aluno.setSaldo(aluno.getSaldo() + valor);
            alunoRepository.save(aluno);
        }

        transacaoOriginal.setStatus(StatusTransacao.ESTORNADA);
        transacaoRepository.save(transacaoOriginal);

        String motivo = (motivoEstorno != null && !motivoEstorno.isBlank())
                ? "Estorno resgate (#" + transacaoOriginal.getId() + "): " + motivoEstorno
                : "Estorno administrativo do resgate #" + transacaoOriginal.getId();

        Transacao compensatoria = Transacao.builder()
                .quantidadeMoedas(valor)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.ESTORNO)
                .status(StatusTransacao.EFETIVADA)
                .transacaoOrigemId(transacaoOriginal.getId())
                .motivo(motivo)
                .aluno(aluno)
                .build();

        return transacaoRepository.save(compensatoria);
    }

    @Override
    public void cancelar(String motivoCancelamento) {
        if (transacaoOriginal.getStatus() != StatusTransacao.PENDENTE) {
            throw new RegraNegocioException("Apenas resgates pendentes podem ser cancelados. Use estorno para operações efetivadas.");
        }
        Cupom cupom = cupomRepository.findByTransacaoId(transacaoOriginal.getId()).orElse(null);
        if (cupom != null) {
            CupomStateFactory.from(cupom).cancelar(cupom);
            cupomRepository.save(cupom);
        }
        transacaoOriginal.setStatus(StatusTransacao.CANCELADA);
        if (motivoCancelamento != null && !motivoCancelamento.isBlank()) {
            transacaoOriginal.setMotivo(transacaoOriginal.getMotivo() + " [Cancelada: " + motivoCancelamento + "]");
        }
        transacaoRepository.save(transacaoOriginal);
    }
}
