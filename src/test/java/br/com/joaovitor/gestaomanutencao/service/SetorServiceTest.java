package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Setor;
import br.com.joaovitor.gestaomanutencao.repository.SetorRepository;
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
class SetorServiceTest {

    @Mock
    private SetorRepository setorRepository;

    @InjectMocks
    private SetorService service;

    @Test
    void inativarSemMotivoDeveLancarExcecao() {
        assertThrows(JustificativaObrigatoriaException.class, () -> service.inativar(1L, null));
        assertThrows(JustificativaObrigatoriaException.class, () -> service.inativar(1L, ""));
    }

    @Test
    void inativarDeveLancarExcecaoQuandoMotivoExceder255Caracteres() {
        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.inativar(1L, "a".repeat(256)));
    }

    @Test
    void inativarDeveLancarExcecaoQuandoSetorNaoExistir() {
        when(setorRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.inativar(1L, "Setor desativado"));
    }

    @Test
    void inativarComMotivoDeveDesativarEGravarMotivo() {
        Setor setor = setor();
        when(setorRepository.findById(1L)).thenReturn(Optional.of(setor));
        when(setorRepository.save(any(Setor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Setor resultado = service.inativar(1L, "Setor desativado permanentemente");

        assertFalse(resultado.getAtivo());
        assertTrue("Setor desativado permanentemente".equals(resultado.getMotivoInativacao()));
    }

    @Test
    void reativarDeveAtivarELimparMotivoSemExigirJustificativa() {
        Setor setor = setor();
        setor.setAtivo(false);
        setor.setMotivoInativacao("Motivo antigo");
        when(setorRepository.findById(1L)).thenReturn(Optional.of(setor));
        when(setorRepository.save(any(Setor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Setor resultado = service.reativar(1L);

        assertTrue(resultado.getAtivo());
        assertNull(resultado.getMotivoInativacao());
    }

    private Setor setor() {
        Setor setor = new Setor();
        setor.setId(1L);
        setor.setNome("Setor Teste");
        setor.setAtivo(true);
        return setor;
    }
}
