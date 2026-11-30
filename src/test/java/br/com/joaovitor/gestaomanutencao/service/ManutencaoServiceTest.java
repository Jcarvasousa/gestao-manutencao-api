package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.dto.PecaUsadaResponseDTO;
import br.com.joaovitor.gestaomanutencao.exception.JustificativaObrigatoriaException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoDadosConclusaoIncompletosException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoDatasInvalidasException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoNaoEstaAbertaException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoSemResponsavelException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import br.com.joaovitor.gestaomanutencao.model.UnidadeMedida;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManutencaoServiceTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Mock
    private ManutencaoRepository manutencaoRepository;

    @Mock
    private MovimentacaoEstoqueService movimentacaoEstoqueService;

    @Mock
    private ApontamentoRepository apontamentoRepository;

    @Mock
    private ServicoTerceiroRepository servicoTerceiroRepository;

    @InjectMocks
    private ManutencaoService service;

    // ------------------------------------------------------------------
    // cancelar
    // ------------------------------------------------------------------

    @Test
    void cancelarDeveLancarExcecaoQuandoMotivoForNuloOuEmBranco() {
        assertThrows(JustificativaObrigatoriaException.class, () -> service.cancelar(7L, null));
        assertThrows(JustificativaObrigatoriaException.class, () -> service.cancelar(7L, "   "));
        verify(manutencaoRepository, never()).buscarPorIdComTrava(anyLong());
    }

    @Test
    void cancelarDeveLancarExcecaoQuandoMotivoExceder255Caracteres() {
        assertThrows(JustificativaObrigatoriaException.class,
                () -> service.cancelar(7L, "a".repeat(256)));
        verify(manutencaoRepository, never()).buscarPorIdComTrava(anyLong());
    }

    @Test
    void cancelarDeveLancarExcecaoQuandoManutencaoNaoExistir() {
        when(manutencaoRepository.buscarPorIdComTrava(7L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.cancelar(7L, "Motivo valido"));
    }

    @Test
    void cancelarDeveBloquearManutencaoConcluidaOuCancelada() {
        for (StatusManutencao status : List.of(StatusManutencao.CONCLUIDA, StatusManutencao.CANCELADA)) {
            Manutencao manutencao = manutencao(status);
            when(manutencaoRepository.buscarPorIdComTrava(7L)).thenReturn(Optional.of(manutencao));

            assertThrows(ManutencaoNaoEstaAbertaException.class, () -> service.cancelar(7L, "Motivo valido"));
            assertEquals(status, manutencao.getStatus());
        }
        verify(movimentacaoEstoqueService, never()).registrarDevolucao(anyLong(), anyLong(), anyInt(), anyString());
        verify(manutencaoRepository, never()).save(any(Manutencao.class));
    }

    @Test
    void cancelarDeveDevolverTodasAsPecasEmOrdemDeIdEMarcarComoCanceladaComMotivo() {
        Manutencao manutencao = manutencao(StatusManutencao.ABERTA);
        when(manutencaoRepository.buscarPorIdComTrava(7L)).thenReturn(Optional.of(manutencao));
        when(movimentacaoEstoqueService.listarPecasUsadas(7L)).thenReturn(List.of(
                pecaUsada(1L, 3), pecaUsada(4L, 2)
        ));

        Manutencao resultado = service.cancelar(7L, "Peca indisponivel no fornecedor");

        String observacao = "Devolução automática por cancelamento da manutenção #7";
        InOrder ordem = inOrder(movimentacaoEstoqueService);
        ordem.verify(movimentacaoEstoqueService).registrarDevolucao(1L, 7L, 3, observacao);
        ordem.verify(movimentacaoEstoqueService).registrarDevolucao(4L, 7L, 2, observacao);
        assertEquals(StatusManutencao.CANCELADA, resultado.getStatus());
        assertEquals("Peca indisponivel no fornecedor", resultado.getMotivoCancelamento());
        assertNull(resultado.getDataConclusao());
        verify(manutencaoRepository).save(manutencao);
    }

    // ------------------------------------------------------------------
    // concluir
    // ------------------------------------------------------------------

    @Test
    void concluirDeveLancarExcecaoQuandoManutencaoJaFinalizada() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.CONCLUIDA)));

        assertThrows(ManutencaoNaoEstaAbertaException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", LocalDate.now(FUSO), LocalDate.now(FUSO), null
        ));
    }

    @Test
    void concluirDeveExigirDescricaoLiberacaoECondicoesDeSeguranca() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));

        assertThrows(ManutencaoDadosConclusaoIncompletosException.class, () -> service.concluir(
                1L, null, true, "seguranca", LocalDate.now(FUSO), LocalDate.now(FUSO), LocalDate.now(FUSO)
        ));
        assertThrows(ManutencaoDadosConclusaoIncompletosException.class, () -> service.concluir(
                1L, "desc", null, "seguranca", LocalDate.now(FUSO), LocalDate.now(FUSO), LocalDate.now(FUSO)
        ));
        assertThrows(ManutencaoDadosConclusaoIncompletosException.class, () -> service.concluir(
                1L, "desc", true, " ", LocalDate.now(FUSO), LocalDate.now(FUSO), LocalDate.now(FUSO)
        ));
    }

    @Test
    void concluirCorretivaSemDataParadaDeveLancarExcecao() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));

        assertThrows(ManutencaoDatasInvalidasException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", LocalDate.now(FUSO), LocalDate.now(FUSO), null
        ));
    }

    @Test
    void concluirDeveLancarExcecaoQuandoDataParadaPosteriorADataInicio() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        LocalDate hoje = LocalDate.now(FUSO);

        assertThrows(ManutencaoDatasInvalidasException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", hoje.minusDays(2), hoje, hoje.minusDays(1)
        ));
    }

    @Test
    void concluirDeveLancarExcecaoQuandoDataInicioPosteriorADataConclusao() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        LocalDate hoje = LocalDate.now(FUSO);

        assertThrows(ManutencaoDatasInvalidasException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", hoje, hoje.minusDays(1), hoje.minusDays(3)
        ));
    }

    @Test
    void concluirDeveLancarExcecaoQuandoDataForFutura() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        LocalDate amanha = LocalDate.now(FUSO).plusDays(1);

        assertThrows(ManutencaoDatasInvalidasException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", amanha, amanha, amanha
        ));
    }

    @Test
    void concluirDeveLancarExcecaoQuandoNaoHouverResponsavel() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        when(apontamentoRepository.existsByManutencaoId(1L)).thenReturn(false);
        when(servicoTerceiroRepository.existsByManutencaoId(1L)).thenReturn(false);
        LocalDate hoje = LocalDate.now(FUSO);

        assertThrows(ManutencaoSemResponsavelException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", hoje.minusDays(2), hoje, hoje.minusDays(3)
        ));
    }

    @Test
    void concluirDeveLancarExcecaoQuandoApontamentoForaDoIntervalo() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        when(apontamentoRepository.existsByManutencaoId(1L)).thenReturn(true);
        lenient().when(servicoTerceiroRepository.existsByManutencaoId(1L)).thenReturn(false);
        LocalDate hoje = LocalDate.now(FUSO);
        LocalDate dataInicio = hoje.minusDays(2);

        Apontamento apontamentoForaDoIntervalo = new Apontamento();
        apontamentoForaDoIntervalo.setData(dataInicio.minusDays(1));
        apontamentoForaDoIntervalo.setHoras(BigDecimal.ONE);
        when(apontamentoRepository.findByManutencaoId(1L)).thenReturn(List.of(apontamentoForaDoIntervalo));

        assertThrows(ManutencaoDatasInvalidasException.class, () -> service.concluir(
                1L, "desc", true, "seguranca", dataInicio, hoje, dataInicio.minusDays(3)
        ));
    }

    @Test
    void concluirComDadosValidosDeveMarcarComoConcluidaEGravarDatas() {
        Manutencao manutencao = manutencaoCorretiva();
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao));
        when(apontamentoRepository.existsByManutencaoId(1L)).thenReturn(true);
        when(apontamentoRepository.findByManutencaoId(1L)).thenReturn(List.of());
        LocalDate hoje = LocalDate.now(FUSO);
        LocalDate dataParada = hoje.minusDays(5);
        LocalDate dataInicio = hoje.minusDays(3);

        Manutencao resultado = service.concluir(
                1L, "Servico concluido", true, "NR12 seguido", dataInicio, hoje, dataParada
        );

        assertEquals(StatusManutencao.CONCLUIDA, resultado.getStatus());
        assertEquals(dataParada, resultado.getDataParada());
        assertEquals(dataInicio.atStartOfDay(), resultado.getDataInicio());
        assertEquals(hoje.atStartOfDay(), resultado.getDataConclusao());
        verify(manutencaoRepository).save(manutencao);
    }

    private PecaUsadaResponseDTO pecaUsada(Long pecaId, int saldo) {
        return new PecaUsadaResponseDTO(pecaId, "PEC-" + pecaId, "Peça", UnidadeMedida.UN, saldo, BigDecimal.ZERO, saldo);
    }

    private Manutencao manutencao(StatusManutencao status) {
        Manutencao manutencao = new Manutencao();
        manutencao.setId(7L);
        manutencao.setStatus(status);
        return manutencao;
    }

    private Manutencao manutencaoCorretiva() {
        Manutencao manutencao = new Manutencao();
        manutencao.setId(1L);
        manutencao.setStatus(StatusManutencao.ABERTA);
        manutencao.setTipo(TipoManutencao.CORRETIVA);
        return manutencao;
    }
}
