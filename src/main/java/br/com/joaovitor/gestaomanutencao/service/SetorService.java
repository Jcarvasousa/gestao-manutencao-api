package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Setor;
import br.com.joaovitor.gestaomanutencao.repository.SetorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SetorService {

    private final SetorRepository setorRepository;

    public SetorService(SetorRepository setorRepository) {
        this.setorRepository = setorRepository;
    }

    @Transactional
    public Setor inativar(Long id, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new JustificativaObrigatoriaException("O motivo é obrigatório para inativar o setor.");
        }
        if (motivo.length() > 255) {
            throw new JustificativaObrigatoriaException("O motivo deve ter no máximo 255 caracteres.");
        }
        Setor setor = buscarOuFalhar(id);
        setor.setAtivo(false);
        setor.setMotivoInativacao(motivo);
        setorRepository.save(setor);
        return setor;
    }

    @Transactional
    public Setor reativar(Long id) {
        Setor setor = buscarOuFalhar(id);
        setor.setAtivo(true);
        setor.setMotivoInativacao(null);
        setorRepository.save(setor);
        return setor;
    }

    private Setor buscarOuFalhar(Long id) {
        return setorRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Setor com ID " + id + " não encontrado."));
    }
}
