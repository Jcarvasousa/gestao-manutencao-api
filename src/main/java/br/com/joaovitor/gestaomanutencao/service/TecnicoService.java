package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TecnicoService {

    private final TecnicoRepository tecnicoRepository;

    public TecnicoService(TecnicoRepository tecnicoRepository) {
        this.tecnicoRepository = tecnicoRepository;
    }

    @Transactional
    public Tecnico inativar(Long id, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new JustificativaObrigatoriaException("O motivo é obrigatório para inativar o técnico.");
        }
        if (motivo.length() > 255) {
            throw new JustificativaObrigatoriaException("O motivo deve ter no máximo 255 caracteres.");
        }
        Tecnico tecnico = buscarOuFalhar(id);
        tecnico.setAtivo(false);
        tecnico.setMotivoInativacao(motivo);
        tecnicoRepository.save(tecnico);
        return tecnico;
    }

    @Transactional
    public Tecnico reativar(Long id) {
        Tecnico tecnico = buscarOuFalhar(id);
        tecnico.setAtivo(true);
        tecnico.setMotivoInativacao(null);
        tecnicoRepository.save(tecnico);
        return tecnico;
    }

    private Tecnico buscarOuFalhar(Long id) {
        return tecnicoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Técnico com ID " + id + " não encontrado."));
    }
}
