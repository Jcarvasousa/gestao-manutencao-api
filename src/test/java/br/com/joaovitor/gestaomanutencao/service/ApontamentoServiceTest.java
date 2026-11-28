package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.ApontamentoInvalidoException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoNaoEstaAbertaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.ServicoTerceiro;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApontamentoServiceTest {

    @Mock
    private ApontamentoRepository apontamentoRepository;

    @Mock
    private ManutencaoRepository manutencaoRepository;

    @Mock
    private TecnicoRepository tecnicoRepository;

    @Mock
    private ServicoTerceiroRepository servicoTerceiroRepository;

    @InjectMocks
    private ApontamentoService service;

    @Test
    void criarDeveRejeitarQuandoNenhumIdInformado() {
        assertThrows(ApontamentoInvalidoException.class,
                () -> service.criar(1L, null, null, LocalDate.now(), BigDecimal.ONE));
        verify(manutencaoRepository, never()).buscarPorIdComTrava(any());
    }

    @Test
    void criarDeveRejeitarQuandoAmbosOsIdsInformados() {
        assertThrows(ApontamentoInvalidoException.class,
                () -> service.criar(1L, 10L, 20L, LocalDate.now(), BigDecimal.ONE));
        verify(manutencaoRepository, never()).buscarPorIdComTrava(any());
    }

    @Test
    void criarComTecnicoDeveGravarApontamento() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.ABERTA)));
        when(tecnicoRepository.findById(10L)).thenReturn(Optional.of(tecnico()));

        Apontamento resultado = service.criar(1L, 10L, null, LocalDate.now(), new BigDecimal("4"));

        assertEquals(10L, resultado.getTecnico().getId());
        assertNull(resultado.getServicoTerceiro());
        verify(apontamentoRepository).save(resultado);
    }

    @Test
    void criarComServicoTerceiroDeOutraManutencaoDeveLancarExcecao() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.ABERTA)));
        ServicoTerceiro servicoDeOutraManutencao = new ServicoTerceiro();
        servicoDeOutraManutencao.setManutencao(manutencaoComId(2L));
        when(servicoTerceiroRepository.findById(99L)).thenReturn(Optional.of(servicoDeOutraManutencao));

        assertThrows(ApontamentoInvalidoException.class,
                () -> service.criar(1L, null, 99L, LocalDate.now(), BigDecimal.ONE));
    }

    @Test
    void criarDeveLancarExcecaoQuandoManutencaoFinalizada() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.CONCLUIDA)));

        assertThrows(ManutencaoNaoEstaAbertaException.class,
                () -> service.criar(1L, 10L, null, LocalDate.now(), BigDecimal.ONE));
    }

    @Test
    void excluirDeveLancarExcecaoQuandoApontamentoNaoPertenceAManutencao() {
        when(manutencaoRepository.buscarPorIdComTrava(1L)).thenReturn(Optional.of(manutencao(StatusManutencao.ABERTA)));
        when(apontamentoRepository.findByIdAndManutencaoId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.excluir(1L, 5L));
    }

    @Test
    void tempoDeReparoDeveSomarAMaiorCargaPorDiaEntreAsPessoas() {
        // dia 1: tecnico A=3h, tecnico B=5h -> maior carga 5h; dia 2: tecnico A=2h -> 2h; total = 7h
        LocalDate dia1 = LocalDate.of(2026, 1, 10);
        LocalDate dia2 = LocalDate.of(2026, 1, 11);
        when(apontamentoRepository.findByManutencaoId(1L)).thenReturn(List.of(
                apontamento(dia1, new BigDecimal("3")),
                apontamento(dia1, new BigDecimal("5")),
                apontamento(dia2, new BigDecimal("2"))
        ));

        BigDecimal tempoReparo = service.calcularTempoReparoHoras(1L);

        assertEquals(new BigDecimal("7"), tempoReparo);
    }

    @Test
    void mttrDeveSerAMediaDoTempoDeReparoEntreAsCorretivasConcluidas() {
        // OS 1: maior carga por dia = 5h (um unico dia). OS 2: dois dias de 4h cada = 8h. Media = (5+8)/2 = 6.5h
        Manutencao os1 = manutencaoCorretivaConcluida(1L);
        Manutencao os2 = manutencaoCorretivaConcluida(2L);

        Apontamento a1 = apontamento(LocalDate.of(2026, 2, 1), new BigDecimal("5"));
        a1.setManutencao(os1);
        Apontamento a2 = apontamento(LocalDate.of(2026, 3, 1), new BigDecimal("4"));
        a2.setManutencao(os2);
        Apontamento a3 = apontamento(LocalDate.of(2026, 3, 2), new BigDecimal("4"));
        a3.setManutencao(os2);

        when(apontamentoRepository.buscarApontamentosDeCorretivasConcluidas()).thenReturn(List.of(a1, a2, a3));

        BigDecimal mttr = service.calcularMttrHoras();

        assertEquals(new BigDecimal("6.50"), mttr);
    }

    @Test
    void mttrDeveSerNuloQuandoNaoHaCorretivasConcluidas() {
        when(apontamentoRepository.buscarApontamentosDeCorretivasConcluidas()).thenReturn(List.of());

        assertNull(service.calcularMttrHoras());
    }

    private Apontamento apontamento(LocalDate data, BigDecimal horas) {
        Apontamento apontamento = new Apontamento();
        apontamento.setManutencao(manutencao(StatusManutencao.ABERTA));
        apontamento.setData(data);
        apontamento.setHoras(horas);
        return apontamento;
    }

    private Manutencao manutencaoCorretivaConcluida(Long id) {
        Manutencao manutencao = new Manutencao();
        manutencao.setId(id);
        manutencao.setTipo(TipoManutencao.CORRETIVA);
        manutencao.setStatus(StatusManutencao.CONCLUIDA);
        return manutencao;
    }

    private Tecnico tecnico() {
        Tecnico tecnico = new Tecnico();
        tecnico.setId(10L);
        tecnico.setNome("Tecnico");
        tecnico.setSalarioMensal(new BigDecimal("5000"));
        tecnico.setCargaHorariaDiaria(new BigDecimal("8"));
        return tecnico;
    }

    private Manutencao manutencao(StatusManutencao status) {
        return manutencaoComId(1L, status);
    }

    private Manutencao manutencaoComId(Long id) {
        return manutencaoComId(id, StatusManutencao.ABERTA);
    }

    private Manutencao manutencaoComId(Long id, StatusManutencao status) {
        Manutencao manutencao = new Manutencao();
        manutencao.setId(id);
        manutencao.setStatus(status);
        return manutencao;
    }
}
