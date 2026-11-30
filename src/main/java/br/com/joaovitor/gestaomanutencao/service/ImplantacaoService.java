package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.model.ConfiguracaoImplantacao;
import br.com.joaovitor.gestaomanutencao.repository.ConfiguracaoImplantacaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImplantacaoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImplantacaoService.class);
    private static final long ID_UNICO = 1L;

    private final ConfiguracaoImplantacaoRepository configuracaoImplantacaoRepository;

    public ImplantacaoService(ConfiguracaoImplantacaoRepository configuracaoImplantacaoRepository) {
        this.configuracaoImplantacaoRepository = configuracaoImplantacaoRepository;
    }

    @Transactional(readOnly = true)
    public boolean estaAtiva() {
        return buscarOuCriar().getImplantacaoAtiva();
    }

    @Transactional
    public ConfiguracaoImplantacao encerrar() {
        ConfiguracaoImplantacao configuracao = buscarOuCriar();
        configuracao.setImplantacaoAtiva(false);
        return configuracaoImplantacaoRepository.save(configuracao);
    }

    @Transactional
    public ConfiguracaoImplantacao reabrir(String justificativa) {
        if (justificativa == null || justificativa.isBlank()) {
            throw new JustificativaObrigatoriaException("A justificativa para reabrir a implantação é obrigatória.");
        }
        if (justificativa.length() > 255) {
            throw new JustificativaObrigatoriaException("A justificativa deve ter no máximo 255 caracteres.");
        }
        LOGGER.info("Implantação reaberta. Justificativa: {}", justificativa);
        ConfiguracaoImplantacao configuracao = buscarOuCriar();
        configuracao.setImplantacaoAtiva(true);
        return configuracaoImplantacaoRepository.save(configuracao);
    }

    private ConfiguracaoImplantacao buscarOuCriar() {
        return configuracaoImplantacaoRepository.findById(ID_UNICO)
                .orElseGet(() -> {
                    ConfiguracaoImplantacao configuracao = new ConfiguracaoImplantacao();
                    configuracao.setId(ID_UNICO);
                    configuracao.setImplantacaoAtiva(true);
                    return configuracaoImplantacaoRepository.save(configuracao);
                });
    }
}
