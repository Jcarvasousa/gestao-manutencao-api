package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustoManutencaoServiceTest {

    @Mock
    private ServicoTerceiroRepository servicoTerceiroRepository;

    @Mock
    private ApontamentoRepository apontamentoRepository;

    @InjectMocks
    private CustoManutencaoService service;

    @Test
    void custoMaoDeObraPorMesEAnoDeveSomarHorasVezesCustoPorHoraMaisServicoTerceiro() {
        Tecnico tecnico = new Tecnico();
        tecnico.setSalarioMensal(new BigDecimal("7700.00"));
        tecnico.setCargaHorariaDiaria(new BigDecimal("8"));
        // custoPorHora = 7700 / (8*22) = 43.75

        Apontamento apontamento = new Apontamento();
        apontamento.setTecnico(tecnico);
        apontamento.setHoras(new BigDecimal("4"));

        when(apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMesEAno(5, 2026))
                .thenReturn(List.of(apontamento));
        when(servicoTerceiroRepository.somarValorServicoTerceiroPorMesEAno(5, 2026))
                .thenReturn(new BigDecimal("300.00"));

        BigDecimal resultado = service.calcularCustoMaoDeObraPorMesEAno(5, 2026);

        // 4h x 43.75 = 175.00 + 300.00 terceiro = 475.00
        assertEquals(0, new BigDecimal("475.00").compareTo(resultado));
    }

    @Test
    void custoMaoDeObraDeveSerApenasServicoTerceiroQuandoNaoHaApontamentosDeTecnico() {
        when(apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMaquinaTotal(9L)).thenReturn(List.of());
        when(servicoTerceiroRepository.somarValorServicoTerceiroPorMaquinaTotal(9L)).thenReturn(new BigDecimal("150.00"));

        BigDecimal resultado = service.calcularCustoMaoDeObraPorMaquinaTotal(9L);

        assertEquals(0, new BigDecimal("150.00").compareTo(resultado));
    }
}
