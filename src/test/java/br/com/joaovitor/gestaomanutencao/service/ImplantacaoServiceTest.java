package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.model.ConfiguracaoImplantacao;
import br.com.joaovitor.gestaomanutencao.repository.ConfiguracaoImplantacaoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImplantacaoServiceTest {

    @Mock
    private ConfiguracaoImplantacaoRepository configuracaoImplantacaoRepository;

    @InjectMocks
    private ImplantacaoService service;

    @Test
    void estaAtivaDeveSerVerdadeiroPorPadraoQuandoNaoHaConfiguracaoSalva() {
        when(configuracaoImplantacaoRepository.findById(1L)).thenReturn(Optional.empty());
        when(configuracaoImplantacaoRepository.save(any(ConfiguracaoImplantacao.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertTrue(service.estaAtiva());
    }

    @Test
    void encerrarDeveDesativarImplantacao() {
        ConfiguracaoImplantacao configuracao = configuracaoAtiva();
        when(configuracaoImplantacaoRepository.findById(1L)).thenReturn(Optional.of(configuracao));
        when(configuracaoImplantacaoRepository.save(any(ConfiguracaoImplantacao.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.encerrar();

        assertFalse(configuracao.getImplantacaoAtiva());
    }

    @Test
    void reabrirSemJustificativaDeveLancarExcecao() {
        assertThrows(JustificativaObrigatoriaException.class, () -> service.reabrir(null));
        assertThrows(JustificativaObrigatoriaException.class, () -> service.reabrir(" "));
    }

    @Test
    void reabrirDeveLancarExcecaoQuandoJustificativaExceder255Caracteres() {
        assertThrows(JustificativaObrigatoriaException.class, () -> service.reabrir("a".repeat(256)));
    }

    @Test
    void reabrirComJustificativaDeveReativarImplantacao() {
        ConfiguracaoImplantacao configuracao = configuracaoAtiva();
        configuracao.setImplantacaoAtiva(false);
        when(configuracaoImplantacaoRepository.findById(1L)).thenReturn(Optional.of(configuracao));
        when(configuracaoImplantacaoRepository.save(any(ConfiguracaoImplantacao.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.reabrir("Contagem adicional necessaria");

        assertTrue(configuracao.getImplantacaoAtiva());
    }

    private ConfiguracaoImplantacao configuracaoAtiva() {
        ConfiguracaoImplantacao configuracao = new ConfiguracaoImplantacao();
        configuracao.setId(1L);
        configuracao.setImplantacaoAtiva(true);
        return configuracao;
    }
}
