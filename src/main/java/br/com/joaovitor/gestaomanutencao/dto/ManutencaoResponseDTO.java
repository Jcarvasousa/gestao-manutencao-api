package br.com.joaovitor.gestaomanutencao.dto;

import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ManutencaoResponseDTO(
        Long id,
        Long maquinaId,
        String maquinaCodigo,
        String problemaDescricao,
        TipoManutencao tipo,
        String descricaoServico,
        StatusManutencao status,
        Boolean maquinaLiberadaParaUso,
        String condicoesSeguranca,
        LocalDateTime dataAbertura,
        LocalDateTime dataInicio,
        LocalDateTime dataConclusao,
        LocalDate dataParada,
        String motivoCancelamento
) {
    public static ManutencaoResponseDTO fromEntity(Manutencao entity) {
        return new ManutencaoResponseDTO(
                entity.getId(),
                entity.getMaquina().getId(),
                entity.getMaquina().getCodigo(),
                entity.getProblemaDescricao(),
                entity.getTipo(),
                entity.getDescricaoServico(),
                entity.getStatus(),
                entity.getMaquinaLiberadaParaUso(),
                entity.getCondicoesSeguranca(),
                entity.getDataAbertura(),
                entity.getDataInicio(),
                entity.getDataConclusao(),
                entity.getDataParada(),
                entity.getMotivoCancelamento()
        );
    }
}
