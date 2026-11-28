package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CustoManutencaoService {

    private final ServicoTerceiroRepository servicoTerceiroRepository;
    private final ApontamentoRepository apontamentoRepository;

    public CustoManutencaoService(
            ServicoTerceiroRepository servicoTerceiroRepository,
            ApontamentoRepository apontamentoRepository
    ) {
        this.servicoTerceiroRepository = servicoTerceiroRepository;
        this.apontamentoRepository = apontamentoRepository;
    }

    public BigDecimal calcularCustoMaoDeObraPorMesEAno(Integer mes, Integer ano) {
        BigDecimal custoServicoTerceiro = servicoTerceiroRepository.somarValorServicoTerceiroPorMesEAno(mes, ano);
        BigDecimal custoMaoDeObraInterna = somarCustoMaoDeObraInterna(
                apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMesEAno(mes, ano)
        );
        return custoServicoTerceiro.add(custoMaoDeObraInterna);
    }

    public BigDecimal calcularCustoMaoDeObraPorMaquinaMesEAno(Long maquinaId, Integer mes, Integer ano) {
        BigDecimal custoServicoTerceiro = servicoTerceiroRepository
                .somarValorServicoTerceiroPorMaquinaMesEAno(maquinaId, mes, ano);
        BigDecimal custoMaoDeObraInterna = somarCustoMaoDeObraInterna(
                apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMaquinaMesEAno(maquinaId, mes, ano)
        );
        return custoServicoTerceiro.add(custoMaoDeObraInterna);
    }

    public BigDecimal calcularCustoMaoDeObraPorMaquinaEAno(Long maquinaId, Integer ano) {
        BigDecimal custoServicoTerceiro = servicoTerceiroRepository
                .somarValorServicoTerceiroPorMaquinaEAno(maquinaId, ano);
        BigDecimal custoMaoDeObraInterna = somarCustoMaoDeObraInterna(
                apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMaquinaEAno(maquinaId, ano)
        );
        return custoServicoTerceiro.add(custoMaoDeObraInterna);
    }

    public BigDecimal calcularCustoMaoDeObraPorMaquinaTotal(Long maquinaId) {
        BigDecimal custoServicoTerceiro = servicoTerceiroRepository
                .somarValorServicoTerceiroPorMaquinaTotal(maquinaId);
        BigDecimal custoMaoDeObraInterna = somarCustoMaoDeObraInterna(
                apontamentoRepository.buscarApontamentosDeTecnicoConcluidosPorMaquinaTotal(maquinaId)
        );
        return custoServicoTerceiro.add(custoMaoDeObraInterna);
    }

    private BigDecimal somarCustoMaoDeObraInterna(List<Apontamento> apontamentos) {
        return apontamentos.stream()
                .map(apontamento -> apontamento.getHoras().multiply(apontamento.getTecnico().getCustoPorHora()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
