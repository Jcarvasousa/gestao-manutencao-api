package br.com.joaovitor.gestaomanutencao.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ApontamentoRequestDTO(
        Long tecnicoId,
        Long servicoTerceiroId,
        @NotNull
        LocalDate data,
        @NotNull
        @Positive
        BigDecimal horas
) {
}
