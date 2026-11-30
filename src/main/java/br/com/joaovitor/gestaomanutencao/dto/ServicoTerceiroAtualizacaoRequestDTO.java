package br.com.joaovitor.gestaomanutencao.dto;

import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ServicoTerceiroAtualizacaoRequestDTO(
        @Positive
        BigDecimal valor,
        String descricao,
        String fornecedor,
        String observacao
) {
}
