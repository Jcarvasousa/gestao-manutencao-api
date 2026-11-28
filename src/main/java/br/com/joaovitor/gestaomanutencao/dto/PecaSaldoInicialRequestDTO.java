package br.com.joaovitor.gestaomanutencao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PecaSaldoInicialRequestDTO(
        @NotNull
        @Positive
        Integer quantidade,
        @NotBlank
        String justificativa,
        @NotNull
        @Positive
        BigDecimal custoUnitario
) {
}
