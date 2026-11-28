package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TecnicoServiceTest {

    @Mock
    private TecnicoRepository tecnicoRepository;

    @InjectMocks
    private TecnicoService service;

    @Test
    void inativarSemMotivoDeveLancarExcecao() {
        assertThrows(JustificativaObrigatoriaException.class, () -> service.inativar(1L, null));
        assertThrows(JustificativaObrigatoriaException.class, () -> service.inativar(1L, "  "));
    }

    @Test
    void inativarDeveLancarExcecaoQuandoMotivoExceder255Caracteres() {
        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.inativar(1L, "a".repeat(256)));
    }

    @Test
    void inativarDeveLancarExcecaoQuandoTecnicoNaoExistir() {
        when(tecnicoRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.inativar(1L, "Desligamento"));
    }

    @Test
    void inativarComMotivoDeveDesativarEGravarMotivo() {
        Tecnico tecnico = tecnico();
        when(tecnicoRepository.findById(1L)).thenReturn(Optional.of(tecnico));
        when(tecnicoRepository.save(any(Tecnico.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Tecnico resultado = service.inativar(1L, "Desligamento da empresa");

        assertFalse(resultado.getAtivo());
        assertTrue(resultado.getMotivoInativacao().equals("Desligamento da empresa"));
    }

    @Test
    void reativarDeveAtivarELimparMotivoSemExigirJustificativa() {
        Tecnico tecnico = tecnico();
        tecnico.setAtivo(false);
        tecnico.setMotivoInativacao("Desligamento");
        when(tecnicoRepository.findById(1L)).thenReturn(Optional.of(tecnico));
        when(tecnicoRepository.save(any(Tecnico.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Tecnico resultado = service.reativar(1L);

        assertTrue(resultado.getAtivo());
        assertNull(resultado.getMotivoInativacao());
    }

    private Tecnico tecnico() {
        Tecnico tecnico = new Tecnico();
        tecnico.setId(1L);
        tecnico.setNome("Tecnico Teste");
        tecnico.setAtivo(true);
        return tecnico;
    }
}
