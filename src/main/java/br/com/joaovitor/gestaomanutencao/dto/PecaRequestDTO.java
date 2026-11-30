package br.com.joaovitor.gestaomanutencao.dto;

import br.com.joaovitor.gestaomanutencao.model.UnidadeMedida;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record PecaRequestDTO(
        @NotBlank
        String codigo,
        @NotBlank
        String nome,
        String categoria,
        UnidadeMedida unidadeMedida,
        String localizacaoFisica,
        @Min(0)
        Integer estoqueMinimo
) {
}
