package br.com.joaovitor.gestaomanutencao.controller;

import br.com.joaovitor.gestaomanutencao.dto.ImplantacaoReabrirRequestDTO;
import br.com.joaovitor.gestaomanutencao.dto.ImplantacaoStatusResponseDTO;
import br.com.joaovitor.gestaomanutencao.service.ImplantacaoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/implantacao")
public class ImplantacaoController {

    private final ImplantacaoService implantacaoService;

    public ImplantacaoController(ImplantacaoService implantacaoService) {
        this.implantacaoService = implantacaoService;
    }

    @GetMapping
    public ResponseEntity<ImplantacaoStatusResponseDTO> status() {
        return ResponseEntity.ok(new ImplantacaoStatusResponseDTO(implantacaoService.estaAtiva()));
    }

    @PatchMapping("/encerrar")
    public ResponseEntity<ImplantacaoStatusResponseDTO> encerrar() {
        implantacaoService.encerrar();
        return ResponseEntity.ok(new ImplantacaoStatusResponseDTO(false));
    }

    @PatchMapping("/reabrir")
    public ResponseEntity<ImplantacaoStatusResponseDTO> reabrir(@RequestBody ImplantacaoReabrirRequestDTO requestDTO) {
        implantacaoService.reabrir(requestDTO.justificativa());
        return ResponseEntity.ok(new ImplantacaoStatusResponseDTO(true));
    }
}
