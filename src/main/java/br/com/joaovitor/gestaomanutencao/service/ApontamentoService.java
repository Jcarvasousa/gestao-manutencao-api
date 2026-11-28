package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.ApontamentoInvalidoException;
import br.com.joaovitor.gestaomanutencao.exception.ManutencaoNaoEstaAbertaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.ServicoTerceiro;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ApontamentoService {

    private final ApontamentoRepository apontamentoRepository;
    private final ManutencaoRepository manutencaoRepository;
    private final TecnicoRepository tecnicoRepository;
    private final ServicoTerceiroRepository servicoTerceiroRepository;

    public ApontamentoService(
            ApontamentoRepository apontamentoRepository,
            ManutencaoRepository manutencaoRepository,
            TecnicoRepository tecnicoRepository,
            ServicoTerceiroRepository servicoTerceiroRepository
    ) {
        this.apontamentoRepository = apontamentoRepository;
        this.manutencaoRepository = manutencaoRepository;
        this.tecnicoRepository = tecnicoRepository;
        this.servicoTerceiroRepository = servicoTerceiroRepository;
    }

    @Transactional
    public Apontamento criar(Long manutencaoId, Long tecnicoId, Long servicoTerceiroId, LocalDate data, BigDecimal horas) {
        boolean temTecnico = tecnicoId != null;
        boolean temServicoTerceiro = servicoTerceiroId != null;
        if (temTecnico == temServicoTerceiro) {
            throw new ApontamentoInvalidoException(
                    "Informe exatamente um entre tecnicoId e servicoTerceiroId no apontamento."
            );
        }

        Manutencao manutencao = buscarManutencaoAberta(manutencaoId, "adicionar apontamento a");

        Apontamento apontamento = new Apontamento();
        apontamento.setManutencao(manutencao);
        apontamento.setData(data);
        apontamento.setHoras(horas);

        if (temTecnico) {
            Tecnico tecnico = tecnicoRepository.findById(tecnicoId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Técnico com ID " + tecnicoId + " não encontrado."));
            apontamento.setTecnico(tecnico);
        } else {
            ServicoTerceiro servicoTerceiro = servicoTerceiroRepository.findById(servicoTerceiroId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Serviço de terceiro com ID " + servicoTerceiroId + " não encontrado."
                    ));
            if (!servicoTerceiro.getManutencao().getId().equals(manutencaoId)) {
                throw new ApontamentoInvalidoException(
                        "O serviço de terceiro " + servicoTerceiroId + " não pertence à manutenção " + manutencaoId + "."
                );
            }
            apontamento.setServicoTerceiro(servicoTerceiro);
        }

        apontamentoRepository.save(apontamento);
        return apontamento;
    }

    @Transactional
    public void excluir(Long manutencaoId, Long apontamentoId) {
        buscarManutencaoAberta(manutencaoId, "remover apontamento de");

        Apontamento apontamento = apontamentoRepository.findByIdAndManutencaoId(apontamentoId, manutencaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Apontamento com ID " + apontamentoId + " não encontrado na manutenção " + manutencaoId + "."
                ));

        apontamentoRepository.delete(apontamento);
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularTempoReparoHoras(Long manutencaoId) {
        return somarMaximoPorDia(apontamentoRepository.findByManutencaoId(manutencaoId));
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularMttrHoras() {
        List<Apontamento> todos = apontamentoRepository.buscarApontamentosDeCorretivasConcluidas();
        if (todos.isEmpty()) {
            return null;
        }

        Map<Long, List<Apontamento>> porManutencao = new HashMap<>();
        for (Apontamento apontamento : todos) {
            porManutencao.computeIfAbsent(apontamento.getManutencao().getId(), id -> new java.util.ArrayList<>())
                    .add(apontamento);
        }

        BigDecimal soma = BigDecimal.ZERO;
        for (List<Apontamento> apontamentosDaOs : porManutencao.values()) {
            soma = soma.add(somarMaximoPorDia(apontamentosDaOs));
        }
        return soma.divide(BigDecimal.valueOf(porManutencao.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal somarMaximoPorDia(List<Apontamento> apontamentos) {
        Map<LocalDate, BigDecimal> maiorCargaPorDia = new HashMap<>();
        for (Apontamento apontamento : apontamentos) {
            maiorCargaPorDia.merge(apontamento.getData(), apontamento.getHoras(), BigDecimal::max);
        }
        return maiorCargaPorDia.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Manutencao buscarManutencaoAberta(Long manutencaoId, String acao) {
        Manutencao manutencao = manutencaoRepository.buscarPorIdComTrava(manutencaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Manutenção com ID " + manutencaoId + " não encontrada."
                ));

        if (manutencao.estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException(
                    "Não é possível " + acao + " manutenção com status: " + manutencao.getStatus()
            );
        }
        return manutencao;
    }
}
