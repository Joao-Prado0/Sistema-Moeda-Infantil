package com.example.moeda_estudantil.service;

import com.example.moeda_estudantil.dto.OperacaoHistoricoDTO;
import com.example.moeda_estudantil.exception.RecursoNaoEncontradoException;
import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.pattern.command.EnviarMoedasCommand;
import com.example.moeda_estudantil.pattern.command.OperacaoCommand;
import com.example.moeda_estudantil.pattern.command.ResgatarVantagemCommand;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.CupomRepository;
import com.example.moeda_estudantil.repository.ProfessorRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Serviço Invoker do padrão Command: registra, consulta, cancela e estorna
 * operações financeiras de forma desacoplada e auditável.
 */
@Service
public class OperacaoHistoricoService {

    private final TransacaoRepository transacaoRepository;
    private final AlunoRepository alunoRepository;
    private final ProfessorRepository professorRepository;
    private final CupomRepository cupomRepository;

    public OperacaoHistoricoService(TransacaoRepository transacaoRepository,
                                    AlunoRepository alunoRepository,
                                    ProfessorRepository professorRepository,
                                    CupomRepository cupomRepository) {
        this.transacaoRepository = transacaoRepository;
        this.alunoRepository = alunoRepository;
        this.professorRepository = professorRepository;
        this.cupomRepository = cupomRepository;
    }

    @Transactional(readOnly = true)
    public List<OperacaoHistoricoDTO> listarHistorico() {
        return transacaoRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(Transacao::getDataHora).reversed())
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public OperacaoHistoricoDTO solicitarCancelamento(Long transacaoId, String motivo) {
        Transacao transacao = buscarTransacaoOuLancar(transacaoId);
        OperacaoCommand command = criarCommand(transacao);
        command.cancelar(motivo);
        return toDTO(transacao);
    }

    @Transactional
    public OperacaoHistoricoDTO executarEstorno(Long transacaoId, String motivo) {
        Transacao transacao = buscarTransacaoOuLancar(transacaoId);
        OperacaoCommand command = criarCommand(transacao);
        Transacao compensatoria = command.estornar(motivo);
        return toDTO(compensatoria);
    }

    private OperacaoCommand criarCommand(Transacao transacao) {
        if (transacao.getTipo() == TipoTransacao.RESGATE_VANTAGEM) {
            return new ResgatarVantagemCommand(alunoRepository, cupomRepository, transacaoRepository, transacao);
        }
        if (transacao.getTipo() == TipoTransacao.BONIFICACAO || transacao.getTipo() == TipoTransacao.ENVIO) {
            return new EnviarMoedasCommand(professorRepository, alunoRepository, transacaoRepository, transacao);
        }
        throw new RegraNegocioException(
                "Operações do tipo " + transacao.getTipo() + " não suportam cancelamento ou estorno.");
    }

    private Transacao buscarTransacaoOuLancar(Long id) {
        return transacaoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Operação/Transação não encontrada com id: " + id));
    }

    private OperacaoHistoricoDTO toDTO(Transacao t) {
        return OperacaoHistoricoDTO.builder()
                .id(t.getId())
                .dataHora(t.getDataHora())
                .tipo(t.getTipo())
                .status(t.getStatus())
                .quantidadeMoedas(t.getQuantidadeMoedas())
                .motivo(t.getMotivo())
                .transacaoOrigemId(t.getTransacaoOrigemId())
                .alunoNome(t.getAluno() != null ? t.getAluno().getNome() : null)
                .professorNome(t.getProfessor() != null ? t.getProfessor().getNome() : null)
                .build();
    }
}
