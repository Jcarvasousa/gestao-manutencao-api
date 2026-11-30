package br.com.joaovitor.gestaomanutencao.controller;

import br.com.joaovitor.gestaomanutencao.dto.ApontamentoRequestDTO;
import br.com.joaovitor.gestaomanutencao.dto.ApontamentoResponseDTO;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.service.ApontamentoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manutencoes/{manutencaoId}/apontamentos")
public class ApontamentoController {

    private final ApontamentoRepository apontamentoRepository;
    private final ManutencaoRepository manutencaoRepository;
    private final ApontamentoService apontamentoService;

    public ApontamentoController(
            ApontamentoRepository apontamentoRepository,
            ManutencaoRepository manutencaoRepository,
            ApontamentoService apontamentoService
    ) {
        this.apontamentoRepository = apontamentoRepository;
        this.manutencaoRepository = manutencaoRepository;
        this.apontamentoService = apontamentoService;
    }

    @PostMapping
    public ResponseEntity<ApontamentoResponseDTO> criar(
            @PathVariable Long manutencaoId,
            @Valid @RequestBody ApontamentoRequestDTO requestDTO
    ) {
        Apontamento apontamento = apontamentoService.criar(
                manutencaoId,
                requestDTO.tecnicoId(),
                requestDTO.servicoTerceiroId(),
                requestDTO.data(),
                requestDTO.horas()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApontamentoResponseDTO.fromEntity(apontamento));
    }

    @DeleteMapping("/{apontamentoId}")
    public ResponseEntity<Void> excluir(@PathVariable Long manutencaoId, @PathVariable Long apontamentoId) {
        apontamentoService.excluir(manutencaoId, apontamentoId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<ApontamentoResponseDTO>> listar(@PathVariable Long manutencaoId) {
        if (!manutencaoRepository.existsById(manutencaoId)) {
            throw new RecursoNaoEncontradoException("Manutenção com ID " + manutencaoId + " não encontrada.");
        }

        List<ApontamentoResponseDTO> apontamentos = apontamentoRepository.findByManutencaoId(manutencaoId)
                .stream()
                .map(ApontamentoResponseDTO::fromEntity)
                .toList();

        return ResponseEntity.ok(apontamentos);
    }
}
