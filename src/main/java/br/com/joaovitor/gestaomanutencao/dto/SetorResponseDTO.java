package br.com.joaovitor.gestaomanutencao.dto;

import br.com.joaovitor.gestaomanutencao.model.Setor;

public record SetorResponseDTO(
        Long id,
        String nome,
        Boolean ativo,
        String motivoInativacao
) {
    public static SetorResponseDTO fromEntity(Setor entity) {
        return new SetorResponseDTO(
                entity.getId(),
                entity.getNome(),
                entity.getAtivo(),
                entity.getMotivoInativacao()
        );
    }
}
