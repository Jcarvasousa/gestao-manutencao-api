package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.repository.MaquinaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaquinaService {

    private final MaquinaRepository maquinaRepository;

    public MaquinaService(MaquinaRepository maquinaRepository) {
        this.maquinaRepository = maquinaRepository;
    }

    @Transactional
    public Maquina atualizarStatus(Long id, StatusMaquina novoStatus, String motivo) {
        Maquina maquina = maquinaRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Máquina com ID " + id + " não encontrada."));

        if (novoStatus == StatusMaquina.INATIVA && (motivo == null || motivo.isBlank())) {
            throw new JustificativaObrigatoriaException("O motivo é obrigatório para inativar a máquina.");
        }
        if (motivo != null && motivo.length() > 255) {
            throw new JustificativaObrigatoriaException("O motivo deve ter no máximo 255 caracteres.");
        }

        maquina.setStatus(novoStatus);
        maquina.setMotivoInativacao(novoStatus == StatusMaquina.INATIVA ? motivo : null);

        maquinaRepository.save(maquina);
        return maquina;
    }
}
