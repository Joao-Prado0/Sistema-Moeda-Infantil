package com.example.moeda_estudantil.service;

import com.example.moeda_estudantil.dto.CupomResponseDTO;
import com.example.moeda_estudantil.dto.VantagemResponseDTO;
import com.example.moeda_estudantil.exception.RecursoNaoEncontradoException;
import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Aluno;
import com.example.moeda_estudantil.model.Cupom;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.Vantagem;
import com.example.moeda_estudantil.model.enums.StatusCupom;
import com.example.moeda_estudantil.model.enums.StatusTransacao;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.pattern.singleton.ConfiguracaoSistema;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.CupomRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;
import com.example.moeda_estudantil.repository.VantagemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class VantagemService {

    private final VantagemRepository vantagemRepository;
    private final AlunoRepository alunoRepository;
    private final TransacaoRepository transacaoRepository;
    private final CupomRepository cupomRepository;
    private final NotificacaoService notificacaoService;

    public VantagemService(VantagemRepository vantagemRepository,
                           AlunoRepository alunoRepository,
                           TransacaoRepository transacaoRepository,
                           CupomRepository cupomRepository,
                           NotificacaoService notificacaoService) {
        this.vantagemRepository = vantagemRepository;
        this.alunoRepository = alunoRepository;
        this.transacaoRepository = transacaoRepository;
        this.cupomRepository = cupomRepository;
        this.notificacaoService = notificacaoService;
    }

    @Transactional(readOnly = true)
    public List<VantagemResponseDTO> listarCatalogo() {
        return vantagemRepository.findAll()
                .stream()
                .map(this::toVantagemResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public CupomResponseDTO resgatar(Long vantagemId, Long alunoId) {
        Vantagem vantagem = vantagemRepository.findById(vantagemId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Vantagem não encontrada com id: " + vantagemId));

        Aluno aluno = alunoRepository.findById(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Aluno não encontrado com id: " + alunoId));

        double custo = vantagem.getCustoMoedas();

        if (aluno.getSaldo() < custo) {
            throw new RegraNegocioException(
                    "Saldo insuficiente para resgatar a vantagem. Saldo atual: " +
                    aluno.getSaldo() + " moedas. Custo da vantagem: " + custo + " moedas.");
        }

        // Debitar saldo
        aluno.setSaldo(aluno.getSaldo() - custo);
        alunoRepository.save(aluno);

        // Criar transação de troca
        LocalDateTime agora = LocalDateTime.now();
        Transacao transacao = Transacao.builder()
                .quantidadeMoedas(custo)
                .dataHora(agora)
                .tipo(TipoTransacao.RESGATE_VANTAGEM)
                .status(StatusTransacao.EFETIVADA)
                .motivo("Resgate: " + vantagem.getTitulo())
                .aluno(aluno)
                .build();
        transacaoRepository.save(transacao);

        int diasValidade = ConfiguracaoSistema.getInstance().getPrazoValidadeCupomDias();

        // Gerar cupom com validade definida pelo Singleton de configurações
        Cupom cupom = Cupom.builder()
                .status(StatusCupom.GERADO)
                .dataResgate(agora)
                .dataExpiracao(agora.plusDays(diasValidade))
                .aluno(aluno)
                .vantagem(vantagem)
                .transacao(transacao)
                .build();
        // O @PrePersist vai gerar o codigo UUID e dataResgate automaticamente
        Cupom cupomSalvo = cupomRepository.save(cupom);

        // E-mails ao aluno e à empresa (US08 e US17), enviados após o commit
        notificacaoService.notificarResgate(cupomSalvo);

        final String nomeEmpresa = vantagem.getEmpresa() != null
                ? vantagem.getEmpresa().getNomeFantasia()
                : "";

        return CupomResponseDTO.builder()
                .id(cupomSalvo.getId())
                .codigo(cupomSalvo.getCodigo().toString())
                .nomeVantagem(vantagem.getTitulo())
                .nomeEmpresa(nomeEmpresa)
                .custo(custo)
                .saldoRestante(aluno.getSaldo())
                .status(cupomSalvo.getStatus())
                .dataResgate(cupomSalvo.getDataResgate())
                .build();
    }

    private VantagemResponseDTO toVantagemResponseDTO(Vantagem v) {
        String nomeEmpresa = v.getEmpresa() != null ? v.getEmpresa().getNomeFantasia() : null;
        return VantagemResponseDTO.builder()
                .id(v.getId())
                .nome(v.getTitulo())
                .descricao(v.getDescricao())
                .nomeEmpresa(nomeEmpresa)
                .custoEmMoedas(v.getCustoMoedas())
                .urlFoto(v.getFotoUrl())
                .build();
    }
}

