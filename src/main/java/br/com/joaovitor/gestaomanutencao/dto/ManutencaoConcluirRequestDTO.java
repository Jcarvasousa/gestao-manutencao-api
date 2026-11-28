package br.com.joaovitor.gestaomanutencao.dto;

import java.time.LocalDate;

public record ManutencaoConcluirRequestDTO(
        String descricaoServico,
        Boolean maquinaLiberadaParaUso,
        String condicoesSeguranca,
        LocalDate dataInicio,
        LocalDate dataConclusao,
        LocalDate dataParada
) {
}
