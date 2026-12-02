package com.example.moeda_estudantil.service;

import com.example.moeda_estudantil.dto.EnvioMoedasRequestDTO;
import com.example.moeda_estudantil.dto.EnvioMoedasResponseDTO;
import com.example.moeda_estudantil.dto.ExtratoProfessorItemDTO;
import com.example.moeda_estudantil.dto.ProfessorAtualizacaoDTO;
import com.example.moeda_estudantil.dto.ProfessorCadastroDTO;
import com.example.moeda_estudantil.dto.ProfessorCriadoDTO;
import com.example.moeda_estudantil.dto.ProfessorDashboardDTO;
import com.example.moeda_estudantil.dto.ProfessorResponseDTO;
import com.example.moeda_estudantil.exception.ConflitoException;
import com.example.moeda_estudantil.exception.RecursoNaoEncontradoException;
import com.example.moeda_estudantil.exception.RegraNegocioException;
import com.example.moeda_estudantil.model.Aluno;
import com.example.moeda_estudantil.model.Departamento;
import com.example.moeda_estudantil.model.Instituicao;
import com.example.moeda_estudantil.model.Professor;
import com.example.moeda_estudantil.model.Transacao;
import com.example.moeda_estudantil.model.enums.PerfilUsuario;
import com.example.moeda_estudantil.model.enums.TipoTransacao;
import com.example.moeda_estudantil.pattern.singleton.ConfiguracaoSistema;
import com.example.moeda_estudantil.repository.AlunoRepository;
import com.example.moeda_estudantil.repository.DepartamentoRepository;
import com.example.moeda_estudantil.repository.InstituicaoRepository;
import com.example.moeda_estudantil.repository.ProfessorRepository;
import com.example.moeda_estudantil.repository.TransacaoRepository;
import com.example.moeda_estudantil.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProfessorService {

    /** Crédito semestral padrão em moedas. */
    public static final double CREDITO_SEMESTRAL = 1000.0;

    private final ProfessorRepository professorRepository;
    private final AlunoRepository alunoRepository;
    private final TransacaoRepository transacaoRepository;
    private final EmailService emailService;
    private final UsuarioRepository usuarioRepository;
    private final InstituicaoRepository instituicaoRepository;
    private final DepartamentoRepository departamentoRepository;

    public ProfessorService(ProfessorRepository professorRepository,
                            AlunoRepository alunoRepository,
                            TransacaoRepository transacaoRepository,
                            EmailService emailService,
                            UsuarioRepository usuarioRepository,
                            InstituicaoRepository instituicaoRepository,
                            DepartamentoRepository departamentoRepository) {
        this.professorRepository = professorRepository;
        this.alunoRepository = alunoRepository;
        this.transacaoRepository = transacaoRepository;
        this.emailService = emailService;
        this.usuarioRepository = usuarioRepository;
        this.instituicaoRepository = instituicaoRepository;
        this.departamentoRepository = departamentoRepository;
    }

    // ── Dashboard ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ProfessorDashboardDTO obterDashboard(Long professorId) {
        Professor professor = buscarProfessorOuLancar(professorId);

        List<Transacao> transacoes = transacaoRepository.findByProfessorId(professorId);

        double totalEnviado = transacoes.stream()
                .filter(t -> t.getTipo() == TipoTransacao.ENVIO)
                .mapToDouble(Transacao::getQuantidadeMoedas)
                .sum();

        List<ExtratoProfessorItemDTO> extrato = transacoes.stream()
                .sorted(Comparator.comparing(Transacao::getDataHora).reversed())
                .map(this::toExtratoProfessorItem)
                .collect(Collectors.toList());

        double creditoConfigurado = ConfiguracaoSistema.getInstance().getCreditoSemestralProfessor();

        return ProfessorDashboardDTO.builder()
                .nome(professor.getNome())
                .cpf(professor.getCpf())
                .departamentoNome(professor.getDepartamento() != null ? professor.getDepartamento().getNome() : null)
                .instituicaoNome(professor.getInstituicao() != null ? professor.getInstituicao().getNome() : null)
                .saldoDisponivel(professor.getSaldo())
                .creditoSemestral(creditoConfigurado)
                .totalEnviado(totalEnviado)
                .extrato(extrato)
                .build();
    }

    // ── Envio de moedas ──────────────────────────────────────────────────────

    @Transactional
    public EnvioMoedasResponseDTO enviarMoedas(Long professorId, EnvioMoedasRequestDTO dto) {
        // Validações de negócio além das anotações Bean Validation
        if (dto.getMotivo() == null || dto.getMotivo().isBlank()) {
            throw new RegraNegocioException("O motivo do envio é obrigatório e não pode ser vazio.");
        }
        if (dto.getQuantidade() == null || dto.getQuantidade() <= 0) {
            throw new RegraNegocioException("A quantidade de moedas deve ser maior que zero.");
        }

        Professor professor = buscarProfessorOuLancar(professorId);

        Aluno aluno = alunoRepository.findById(dto.getAlunoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Aluno não encontrado com id: " + dto.getAlunoId()));

        double quantidade = dto.getQuantidade();
        double limitePorEnvio = ConfiguracaoSistema.getInstance().getLimiteMoedasPorEnvio();
        if (quantidade > limitePorEnvio) {
            throw new RegraNegocioException(
                    "Quantidade excede o limite configurado por envio (" + limitePorEnvio + " moedas).");
        }

        if (professor.getSaldo() < quantidade) {
            throw new RegraNegocioException(
                    "Saldo insuficiente para realizar o envio. " +
                    "Saldo disponível: " + professor.getSaldo() + " moedas. " +
                    "Tentativa de envio: " + quantidade + " moedas.");
        }

        // Debitar do professor
        professor.setSaldo(professor.getSaldo() - quantidade);
        professorRepository.save(professor);

        // Creditar no aluno
        aluno.setSaldo(aluno.getSaldo() + quantidade);
        alunoRepository.save(aluno);

        LocalDateTime agora = LocalDateTime.now();

        // Transação do professor (débito)
        Transacao transacaoProfessor = Transacao.builder()
                .quantidadeMoedas(quantidade)
                .dataHora(agora)
                .tipo(TipoTransacao.ENVIO)
                .motivo(dto.getMotivo())
                .professor(professor)
                .build();
        Transacao salva = transacaoRepository.save(transacaoProfessor);

        // Transação do aluno (crédito por bonificação)
        Transacao transacaoAluno = Transacao.builder()
                .quantidadeMoedas(quantidade)
                .dataHora(agora)
                .tipo(TipoTransacao.BONIFICACAO)
                .motivo(dto.getMotivo())
                .aluno(aluno)
                .professor(professor)
                .build();
        transacaoRepository.save(transacaoAluno);

        // Notificar aluno por e-mail após o commit da transação (US05)
        final String emailAluno = aluno.getEmail();
        final String nomeAluno = aluno.getNome();
        final String nomeProfessor = professor.getNome();
        final Double qtdMoedas = quantidade;
        final String motivoEnvio = dto.getMotivo();

        executarAposCommit(() -> {
            try {
                emailService.enviarAvisoRecebimentoMoedas(
                        emailAluno,
                        qtdMoedas,
                        nomeProfessor,
                        motivoEnvio
                );
            } catch (Exception e) {
                // Falha no envio nunca desfaz a transação
            }
        });

        return EnvioMoedasResponseDTO.builder()
                .transacaoId(salva.getId())
                .quantidade(quantidade)
                .motivo(dto.getMotivo())
                .tipo(TipoTransacao.ENVIO)
                .dataHora(salva.getDataHora())
                .nomeAluno(aluno.getNome())
                .saldoRestanteProfessor(professor.getSaldo())
                .build();
    }

    // ── Crédito semestral ────────────────────────────────────────────────────

    /**
     * Aplica o crédito semestral acumulável de 1.000 moedas para todos os professores em uma única transação,
     * garantindo idempotência para o mesmo período semestral.
     *
     * @param semestre Período opcional (ex: "2026/2"). Se nulo, calculado a partir da data atual.
     * @return Quantidade de professores que receberam o crédito.
     */
    @Transactional
    public int aplicarCreditoSemestralIdempotente(String semestre) {
        if (semestre == null || semestre.isBlank()) {
            LocalDate agora = LocalDate.now();
            int mes = agora.getMonthValue();
            semestre = agora.getYear() + "/" + (mes <= 6 ? "1" : "2");
        }

        String motivo = "Crédito semestral " + semestre;

        // Verificação real de idempotência no banco de dados
        if (transacaoRepository.existsByTipoAndMotivo(TipoTransacao.CREDITO_SEMESTRAL, motivo)) {
            throw new ConflitoException("O crédito semestral para o período " + semestre + " já foi aplicado anteriormente.");
        }

        List<Professor> professores = professorRepository.findAll();
        if (professores.isEmpty()) {
            return 0;
        }

        double creditoSemestral = ConfiguracaoSistema.getInstance().getCreditoSemestralProfessor();
        LocalDateTime agora = LocalDateTime.now();
        for (Professor professor : professores) {
            professor.setSaldo(professor.getSaldo() + creditoSemestral);
            professorRepository.save(professor);

            Transacao transacao = Transacao.builder()
                    .quantidadeMoedas(creditoSemestral)
                    .dataHora(agora)
                    .tipo(TipoTransacao.CREDITO_SEMESTRAL)
                    .motivo(motivo)
                    .professor(professor)
                    .build();
            transacaoRepository.save(transacao);
        }

        return professores.size();
    }

    /**
     * Adiciona {@value #CREDITO_SEMESTRAL} moedas ao saldo do professor
     * e registra uma {@link TipoTransacao#CREDITO_SEMESTRAL} no histórico.
     */
    @Transactional
    public void aplicarCreditoSemestral(Long professorId) {
        Professor professor = buscarProfessorOuLancar(professorId);
        double creditoSemestral = ConfiguracaoSistema.getInstance().getCreditoSemestralProfessor();

        professor.setSaldo(professor.getSaldo() + creditoSemestral);
        professorRepository.save(professor);

        transacaoRepository.save(Transacao.builder()
                .quantidadeMoedas(creditoSemestral)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.CREDITO_SEMESTRAL)
                .motivo("Crédito semestral")
                .professor(professor)
                .build());
    }

    /**
     * Aplica o crédito semestral acumulável para todos os professores cadastrados.
     */
    @Transactional
    public List<Professor> aplicarCreditoSemestralEmLote() {
        List<Professor> professores = professorRepository.findAll();
        for (Professor prof : professores) {
            aplicarCreditoSemestral(prof.getId());
        }
        return professores;
    }

    // ── CRUD Professor (Perfil, Atualização, Exclusão) ─────────────────────────

    @Transactional(readOnly = true)
    public ProfessorResponseDTO buscarPorId(Long id) {
        Professor professor = buscarProfessorOuLancar(id);
        return toResponseDTO(professor);
    }

    @Transactional
    public ProfessorResponseDTO atualizar(Long id, ProfessorAtualizacaoDTO dto) {
        Professor professor = buscarProfessorOuLancar(id);

        if (!professor.getEmail().equalsIgnoreCase(dto.getEmail()) && usuarioRepository.existsByEmail(dto.getEmail())) {
            throw new RegraNegocioException("E-mail já está em uso por outro usuário: " + dto.getEmail());
        }

        if (!professor.getCpf().equals(dto.getCpf()) && professorRepository.existsByCpf(dto.getCpf())) {
            throw new RegraNegocioException("CPF já cadastrado para outro professor: " + dto.getCpf());
        }

        Instituicao instituicao = instituicaoRepository.findById(dto.getInstituicaoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instituição não encontrada com id: " + dto.getInstituicaoId()));

        Departamento departamento = departamentoRepository.findById(dto.getDepartamentoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Departamento não encontrado com id: " + dto.getDepartamentoId()));

        professor.setNome(dto.getNome());
        professor.setEmail(dto.getEmail());
        professor.setCpf(dto.getCpf());
        professor.setInstituicao(instituicao);
        professor.setDepartamento(departamento);

        if (dto.getSenha() != null && !dto.getSenha().isBlank()) {
            professor.setSenha(dto.getSenha());
        }

        Professor atualizado = professorRepository.save(professor);
        return toResponseDTO(atualizado);
    }

    @Transactional
    public void deletar(Long id) {
        Professor professor = buscarProfessorOuLancar(id);

        List<Transacao> transacoes = transacaoRepository.findByProfessorId(id);
        for (Transacao t : transacoes) {
            if (t.getTipo() == TipoTransacao.CREDITO_SEMESTRAL || t.getAluno() == null) {
                transacaoRepository.delete(t);
            } else {
                // Mantém o extrato do aluno desassociando o professor excluído
                t.setProfessor(null);
                transacaoRepository.save(t);
            }
        }

        professorRepository.delete(professor);
    }

    @Transactional
    public ProfessorCriadoDTO cadastrar(ProfessorCadastroDTO dto) {
        if (usuarioRepository.existsByEmail(dto.getEmail())) {
            throw new RegraNegocioException("E-mail já cadastrado no sistema: " + dto.getEmail());
        }
        if (professorRepository.existsByCpf(dto.getCpf())) {
            throw new RegraNegocioException("CPF já cadastrado no sistema: " + dto.getCpf());
        }

        Instituicao instituicao = instituicaoRepository.findById(dto.getInstituicaoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Instituição não encontrada com id: " + dto.getInstituicaoId()));

        Departamento departamento = departamentoRepository.findById(dto.getDepartamentoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Departamento não encontrado com id: " + dto.getDepartamentoId()));

        Professor professor = new Professor(
                null,
                dto.getEmail(),
                dto.getSenha(),
                PerfilUsuario.PROFESSOR,
                LocalDateTime.now(),
                dto.getNome(),
                dto.getCpf(),
                CREDITO_SEMESTRAL,
                departamento,
                instituicao
        );

        Professor salvo = professorRepository.save(professor);

        transacaoRepository.save(Transacao.builder()
                .quantidadeMoedas(CREDITO_SEMESTRAL)
                .dataHora(LocalDateTime.now())
                .tipo(TipoTransacao.CREDITO_SEMESTRAL)
                .motivo("Crédito semestral inicial")
                .professor(salvo)
                .build());

        return new ProfessorCriadoDTO(salvo.getId(), salvo.getNome(), salvo.getEmail(), salvo.getCpf());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private void executarAposCommit(Runnable acao) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    acao.run();
                }
            });
        } else {
            acao.run();
        }
    }

    private Professor buscarProfessorOuLancar(Long professorId) {
        return professorRepository.findById(professorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Professor não encontrado com id: " + professorId));
    }

    private ExtratoProfessorItemDTO toExtratoProfessorItem(Transacao t) {
        boolean ehCredito = t.getTipo() == TipoTransacao.CREDITO_SEMESTRAL;
        double valor = ehCredito ? t.getQuantidadeMoedas() : -t.getQuantidadeMoedas();
        String nomeAluno = (t.getAluno() != null) ? t.getAluno().getNome() : null;

        return ExtratoProfessorItemDTO.builder()
                .data(t.getDataHora())
                .tipo(t.getTipo())
                .nomeAluno(nomeAluno)
                .motivo(t.getMotivo())
                .valor(valor)
                .build();
    }

    private ProfessorResponseDTO toResponseDTO(Professor p) {
        return ProfessorResponseDTO.builder()
                .id(p.getId())
                .email(p.getEmail())
                .perfil(p.getPerfil())
                .dataCriacao(p.getDataCriacao())
                .nome(p.getNome())
                .cpf(p.getCpf())
                .saldo(p.getSaldo())
                .instituicaoId(p.getInstituicao() != null ? p.getInstituicao().getId() : null)
                .instituicaoNome(p.getInstituicao() != null ? p.getInstituicao().getNome() : null)
                .departamentoId(p.getDepartamento() != null ? p.getDepartamento().getId() : null)
                .departamentoNome(p.getDepartamento() != null ? p.getDepartamento().getNome() : null)
                .build();
    }
}
