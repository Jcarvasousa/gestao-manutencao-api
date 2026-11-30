package br.com.joaovitor.gestaomanutencao.dto;

import br.com.joaovitor.gestaomanutencao.model.Apontamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ApontamentoResponseDTO(
        Long id,
        Long manutencaoId,
        Long tecnicoId,
        String tecnicoNome,
        Long servicoTerceiroId,
        LocalDate data,
        BigDecimal horas,
        BigDecimal custoMaoDeObra
) {
    public static ApontamentoResponseDTO fromEntity(Apontamento entity) {
        boolean temTecnico = entity.getTecnico() != null;
        return new ApontamentoResponseDTO(
                entity.getId(),
                entity.getManutencao().getId(),
                temTecnico ? entity.getTecnico().getId() : null,
                temTecnico ? entity.getTecnico().getNome() : null,
                entity.getServicoTerceiro() == null ? null : entity.getServicoTerceiro().getId(),
                entity.getData(),
                entity.getHoras(),
                temTecnico ? entity.getHoras().multiply(entity.getTecnico().getCustoPorHora()) : null
        );
    }
}
