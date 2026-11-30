package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.ManutencaoNaoEstaAbertaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.ServicoTerceiro;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicoTerceiroServiceTest {

    @Mock
    private ServicoTerceiroRepository servicoTerceiroRepository;

    @Mock
    private ManutencaoRepository manutencaoRepository;

    @Mock
    private ApontamentoRepository apontamentoRepository;

    @InjectMocks
    private ServicoTerceiroService service;

    @Test
    void criarDeveGravarValorDescricaoEFornecedor() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.ABERTA)));

        ServicoTerceiro resultado = service.criar(1L, new BigDecimal("450.00"), "Solda", "Fornecedor X");

        assertEquals(new BigDecimal("450.00"), resultado.getValor());
        assertEquals("Solda", resultado.getDescricao());
        assertEquals("Fornecedor X", resultado.getFornecedor());
        verify(servicoTerceiroRepository).save(resultado);
    }

    @Test
    void criarDeveLancarExcecaoQuandoManutencaoEstiverFinalizada() {
        for (StatusManutencao status : java.util.List.of(StatusManutencao.CONCLUIDA, StatusManutencao.CANCELADA)) {
            when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(status)));

            assertThrows(ManutencaoNaoEstaAbertaException.class,
                    () -> service.criar(1L, new BigDecimal("100"), "x", null));
        }
        verify(servicoTerceiroRepository, never()).save(any(ServicoTerceiro.class));
    }

    @Test
    void criarDeveLancarExcecaoQuandoManutencaoNaoExistir() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.criar(1L, new BigDecimal("100"), "x", null));
    }

    @Test
    void manutencaoPodeTerVariasNotasDeTerceiro() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.ABERTA)));

        service.criar(1L, new BigDecimal("100.00"), "Nota 1", "Fornecedor A");
        service.criar(1L, new BigDecimal("200.00"), "Nota 2", "Fornecedor B");

        verify(servicoTerceiroRepository, org.mockito.Mockito.times(2)).save(any(ServicoTerceiro.class));
    }

    @Test
    void atualizarDeveAlterarValorDescricaoFornecedorEObservacao() {
        ServicoTerceiro servico = servico(StatusManutencao.ABERTA);
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico));

        ServicoTerceiro resultado = service.atualizar(5L, new BigDecimal("95.00"), "Nova descricao", "Novo fornecedor", "obs");

        assertEquals(new BigDecimal("95.00"), resultado.getValor());
        assertEquals("Nova descricao", resultado.getDescricao());
        assertEquals("Novo fornecedor", resultado.getFornecedor());
        assertEquals("obs", resultado.getObservacao());
    }

    @Test
    void atualizarDeveLancarExcecaoQuandoManutencaoEstiverConcluida() {
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico(StatusManutencao.CONCLUIDA)));

        assertThrows(ManutencaoNaoEstaAbertaException.class,
                () -> service.atualizar(5L, BigDecimal.TEN, "x", null, null));
    }

    @Test
    void atualizarDeveLancarExcecaoQuandoManutencaoEstiverCancelada() {
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico(StatusManutencao.CANCELADA)));

        assertThrows(ManutencaoNaoEstaAbertaException.class,
                () -> service.atualizar(5L, BigDecimal.TEN, "x", null, null));
    }

    @Test
    void excluirDeveLancarExcecaoQuandoManutencaoEstiverFinalizada() {
        for (StatusManutencao status : java.util.List.of(StatusManutencao.CONCLUIDA, StatusManutencao.CANCELADA)) {
            ServicoTerceiro servico = servico(status);
            when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico));

            assertThrows(ManutencaoNaoEstaAbertaException.class, () -> service.excluir(5L));
        }
        verify(servicoTerceiroRepository, never()).delete(any(ServicoTerceiro.class));
    }

    @Test
    void excluirDeveRemoverServicoDeManutencaoAberta() {
        ServicoTerceiro servico = servico(StatusManutencao.ABERTA);
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico));

        service.excluir(5L);

        verify(servicoTerceiroRepository).delete(servico);
    }

    @Test
    void excluirDeveApagarApontamentosDoTerceiroAntesDeExcluir() {
        ServicoTerceiro servico = servico(StatusManutencao.ABERTA);
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico));

        service.excluir(5L);

        org.mockito.InOrder ordem = org.mockito.Mockito.inOrder(apontamentoRepository, servicoTerceiroRepository);
        ordem.verify(apontamentoRepository).deleteByServicoTerceiroId(5L);
        ordem.verify(servicoTerceiroRepository).delete(servico);
    }

    @Test
    void excluirDeveLancarExcecaoEmOsFinalizadaSemApagarApontamentos() {
        ServicoTerceiro servico = servico(StatusManutencao.CONCLUIDA);
        when(servicoTerceiroRepository.findById(5L)).thenReturn(Optional.of(servico));

        assertThrows(ManutencaoNaoEstaAbertaException.class, () -> service.excluir(5L));

        verify(apontamentoRepository, never()).deleteByServicoTerceiroId(any());
    }

    private ServicoTerceiro servico(StatusManutencao status) {
        ServicoTerceiro servico = new ServicoTerceiro();
        servico.setId(5L);
        servico.setManutencao(manutencao(status));
        servico.setValor(new BigDecimal("100.00"));
        servico.setDescricao("Solda");
        return servico;
    }

    private Manutencao manutencao(StatusManutencao status) {
        Manutencao manutencao = new Manutencao();
        manutencao.setId(1L);
        manutencao.setStatus(status);
        return manutencao;
    }
}
