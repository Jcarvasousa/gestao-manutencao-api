package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.repository.MaquinaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaquinaServiceTest {

    @Mock
    private MaquinaRepository maquinaRepository;

    @InjectMocks
    private MaquinaService service;

    @Test
    void atualizarStatusParaInativaSemMotivoDeveLancarExcecao() {
        when(maquinaRepository.findById(1L)).thenReturn(Optional.of(maquina()));

        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.atualizarStatus(1L, StatusMaquina.INATIVA, null));
        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.atualizarStatus(1L, StatusMaquina.INATIVA, " "));
    }

    @Test
    void atualizarStatusDeveLancarExcecaoQuandoMotivoExceder255Caracteres() {
        when(maquinaRepository.findById(1L)).thenReturn(Optional.of(maquina()));

        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.atualizarStatus(1L, StatusMaquina.INATIVA, "a".repeat(256)));
    }

    @Test
    void atualizarStatusDeveLancarExcecaoQuandoMaquinaNaoExistir() {
        when(maquinaRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.atualizarStatus(1L, StatusMaquina.PARADA, null));
    }

    @Test
    void atualizarStatusParaInativaComMotivoDeveGravarMotivo() {
        Maquina maquina = maquina();
        when(maquinaRepository.findById(1L)).thenReturn(Optional.of(maquina));
        when(maquinaRepository.save(any(Maquina.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Maquina resultado = service.atualizarStatus(1L, StatusMaquina.INATIVA, "Fim de vida util do equipamento");

        assertEquals(StatusMaquina.INATIVA, resultado.getStatus());
        assertEquals("Fim de vida util do equipamento", resultado.getMotivoInativacao());
    }

    @Test
    void atualizarStatusParaStatusDiferenteDeInativaNaoExigeMotivoELimpaMotivoAnterior() {
        Maquina maquina = maquina();
        maquina.setStatus(StatusMaquina.INATIVA);
        maquina.setMotivoInativacao("Motivo antigo");
        when(maquinaRepository.findById(1L)).thenReturn(Optional.of(maquina));
        when(maquinaRepository.save(any(Maquina.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Maquina resultado = service.atualizarStatus(1L, StatusMaquina.ATIVA, null);

        assertEquals(StatusMaquina.ATIVA, resultado.getStatus());
        assertNull(resultado.getMotivoInativacao());
    }

    private Maquina maquina() {
        Maquina maquina = new Maquina();
        maquina.setId(1L);
        maquina.setCodigo("MAQ-001");
        maquina.setDescricao("Maquina Teste");
        maquina.setStatus(StatusMaquina.ATIVA);
        return maquina;
    }
}
