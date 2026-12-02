package com.example.moeda_estudantil.controller;

import com.example.moeda_estudantil.dto.ConfiguracaoSistemaDTO;
import com.example.moeda_estudantil.dto.CreditoSemestralRequestDTO;
import com.example.moeda_estudantil.dto.EstornoRequestDTO;
import com.example.moeda_estudantil.dto.OperacaoHistoricoDTO;
import com.example.moeda_estudantil.exception.AcessoNegadoException;
import com.example.moeda_estudantil.pattern.singleton.ConfiguracaoSistema;
import com.example.moeda_estudantil.service.OperacaoHistoricoService;
import com.example.moeda_estudantil.service.ProfessorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminController {

    private final ProfessorService professorService;
    private final OperacaoHistoricoService operacaoHistoricoService;
    private final String adminKey;

    public AdminController(ProfessorService professorService, String adminKey) {
        this(professorService, null, adminKey);
    }

    @Autowired
    public AdminController(ProfessorService professorService,
                           OperacaoHistoricoService operacaoHistoricoService,
                           @Value("${app.admin.key:${ADMIN_KEY:admin-secret-key}}") String adminKey) {
        this.professorService = professorService;
        this.operacaoHistoricoService = operacaoHistoricoService;
        this.adminKey = adminKey;
    }

    /**
     * Dispara o crédito semestral acumulável para cada professor cadastrado.
     * Valor lido do Singleton {@link ConfiguracaoSistema}.
     */
    @PostMapping("/creditos-semestrais")
    public ResponseEntity<Map<String, Object>> aplicarCreditosSemestrais(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida,
            @RequestBody(required = false) CreditoSemestralRequestDTO dto) {

        validarChaveAdmin(chaveRecebida);

        String semestre = (dto != null && dto.getSemestre() != null && !dto.getSemestre().isBlank())
                ? dto.getSemestre().trim()
                : calcularSemestreAtual();

        int totalCreditados = professorService.aplicarCreditoSemestralIdempotente(semestre);
        double valorCredito = ConfiguracaoSistema.getInstance().getCreditoSemestralProfessor();

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("semestre", semestre);
        resposta.put("professoresCreditados", totalCreditados);
        resposta.put("valorCredito", valorCredito);
        if (totalCreditados == 0) {
            resposta.put("mensagem", "Nenhum professor cadastrado no sistema para creditar.");
        } else {
            resposta.put("mensagem", String.format(
                    "Crédito semestral de %.0f moedas aplicado com sucesso a %d professor(es) referente ao semestre %s.",
                    valorCredito, totalCreditados, semestre));
        }

        return ResponseEntity.ok(resposta);
    }

    // ── Configurações Centralizadas (Singleton) ─────────────────────────────

    @GetMapping("/configuracoes")
    public ResponseEntity<ConfiguracaoSistemaDTO> obterConfiguracoes(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida) {
        validarChaveAdmin(chaveRecebida);
        return ResponseEntity.ok(toConfigDTO(ConfiguracaoSistema.getInstance()));
    }

    @PutMapping("/configuracoes")
    public ResponseEntity<ConfiguracaoSistemaDTO> atualizarConfiguracoes(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida,
            @RequestBody ConfiguracaoSistemaDTO dto) {
        validarChaveAdmin(chaveRecebida);
        ConfiguracaoSistema config = ConfiguracaoSistema.getInstance();
        config.atualizarConfiguracoes(
                dto.getCreditoSemestralProfessor(),
                dto.getPrazoValidadeCupomDias(),
                dto.getLimiteMoedasPorEnvio(),
                dto.getPercentualMaximoBeneficio()
        );
        return ResponseEntity.ok(toConfigDTO(config));
    }

    // ── Histórico, Cancelamento e Estorno (Command) ─────────────────────────

    @GetMapping("/operacoes")
    public ResponseEntity<List<OperacaoHistoricoDTO>> listarOperacoes(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida) {
        validarChaveAdmin(chaveRecebida);
        return ResponseEntity.ok(operacaoHistoricoService.listarHistorico());
    }

    @PostMapping("/operacoes/{id}/cancelar")
    public ResponseEntity<OperacaoHistoricoDTO> cancelarOperacao(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida,
            @PathVariable Long id,
            @RequestBody(required = false) EstornoRequestDTO dto) {
        validarChaveAdmin(chaveRecebida);
        String motivo = dto != null ? dto.getMotivo() : null;
        return ResponseEntity.ok(operacaoHistoricoService.solicitarCancelamento(id, motivo));
    }

    @PostMapping("/operacoes/{id}/estorno")
    public ResponseEntity<OperacaoHistoricoDTO> estornarOperacao(
            @RequestHeader(value = "X-Admin-Key", required = false) String chaveRecebida,
            @PathVariable Long id,
            @RequestBody(required = false) EstornoRequestDTO dto) {
        validarChaveAdmin(chaveRecebida);
        String motivo = dto != null ? dto.getMotivo() : null;
        return ResponseEntity.ok(operacaoHistoricoService.executarEstorno(id, motivo));
    }

    private void validarChaveAdmin(String chaveRecebida) {
        if (chaveRecebida == null || !chaveRecebida.equals(this.adminKey)) {
            throw new AcessoNegadoException("Chave administrativa inválida ou não fornecida no cabeçalho X-Admin-Key.");
        }
    }

    private ConfiguracaoSistemaDTO toConfigDTO(ConfiguracaoSistema config) {
        return ConfiguracaoSistemaDTO.builder()
                .creditoSemestralProfessor(config.getCreditoSemestralProfessor())
                .prazoValidadeCupomDias(config.getPrazoValidadeCupomDias())
                .limiteMoedasPorEnvio(config.getLimiteMoedasPorEnvio())
                .percentualMaximoBeneficio(config.getPercentualMaximoBeneficio())
                .build();
    }

    private String calcularSemestreAtual() {
        LocalDate agora = LocalDate.now();
        int mes = agora.getMonthValue();
        return agora.getYear() + "/" + (mes <= 6 ? "1" : "2");
    }
}
