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
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class ManutencaoService {

    private final ManutencaoRepository manutencaoRepository;
    private final MovimentacaoEstoqueService movimentacaoEstoqueService;
    private final ApontamentoRepository apontamentoRepository;
    private final ServicoTerceiroRepository servicoTerceiroRepository;

    public ManutencaoService(
            ManutencaoRepository manutencaoRepository,
            MovimentacaoEstoqueService movimentacaoEstoqueService,
            ApontamentoRepository apontamentoRepository,
            ServicoTerceiroRepository servicoTerceiroRepository
    ) {
        this.manutencaoRepository = manutencaoRepository;
        this.movimentacaoEstoqueService = movimentacaoEstoqueService;
        this.apontamentoRepository = apontamentoRepository;
        this.servicoTerceiroRepository = servicoTerceiroRepository;
    }

    @Transactional
    public Manutencao concluir(
            Long id,
            String descricaoServico,
            Boolean maquinaLiberadaParaUso,
            String condicoesSeguranca,
            LocalDate dataInicio,
            LocalDate dataConclusao,
            LocalDate dataParada
    ) {
        Manutencao manutencao = manutencaoRepository.buscarPorIdComTrava(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Manutenção com ID " + id + " não encontrada."));

        if (manutencao.estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException("A manutenção já está finalizada.");
        }

        if (descricaoServico == null || descricaoServico.isBlank()) {
            throw new ManutencaoDadosConclusaoIncompletosException(
                    "A descrição do serviço executado é obrigatória para concluir a manutenção."
            );
        }
        if (maquinaLiberadaParaUso == null) {
            throw new ManutencaoDadosConclusaoIncompletosException(
                    "É obrigatório informar se a máquina foi liberada para uso para concluir a manutenção."
            );
        }
        if (condicoesSeguranca == null || condicoesSeguranca.isBlank()) {
            throw new ManutencaoDadosConclusaoIncompletosException(
                    "As condições de segurança (NR12) são obrigatórias para concluir a manutenção."
            );
        }
        if (dataInicio == null || dataConclusao == null) {
            throw new ManutencaoDatasInvalidasException(
                    "As datas de início e de conclusão são obrigatórias para concluir a manutenção."
            );
        }

        boolean corretiva = manutencao.getTipo() == TipoManutencao.CORRETIVA;
        if (corretiva && dataParada == null) {
            throw new ManutencaoDatasInvalidasException(
                    "A data de parada da máquina é obrigatória para concluir uma manutenção corretiva."
            );
        }

        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        if (dataInicio.isAfter(hoje) || dataConclusao.isAfter(hoje) || (dataParada != null && dataParada.isAfter(hoje))) {
            throw new ManutencaoDatasInvalidasException("Nenhuma das datas da manutenção pode estar no futuro.");
        }
        if (dataParada != null && dataParada.isAfter(dataInicio)) {
            throw new ManutencaoDatasInvalidasException("A data de parada não pode ser posterior à data de início.");
        }
        if (dataInicio.isAfter(dataConclusao)) {
            throw new ManutencaoDatasInvalidasException("A data de início não pode ser posterior à data de conclusão.");
        }

        boolean temResponsavel = apontamentoRepository.existsByManutencaoId(id)
                || servicoTerceiroRepository.existsByManutencaoId(id);
        if (!temResponsavel) {
            throw new ManutencaoSemResponsavelException(
                    "A manutenção precisa de um técnico responsável ou de um serviço de terceiro vinculado para ser concluída."
            );
        }

        for (Apontamento apontamento : apontamentoRepository.findByManutencaoId(id)) {
            LocalDate dataApontamento = apontamento.getData();
            if (dataApontamento.isBefore(dataInicio) || dataApontamento.isAfter(dataConclusao)) {
                throw new ManutencaoDatasInvalidasException(
                        "O apontamento de " + dataApontamento + " está fora do intervalo entre o início e a conclusão da manutenção."
                );
            }
        }

        manutencao.setDescricaoServico(descricaoServico);
        manutencao.setMaquinaLiberadaParaUso(maquinaLiberadaParaUso);
        manutencao.setCondicoesSeguranca(condicoesSeguranca);
        manutencao.setDataInicio(dataInicio.atStartOfDay());
        manutencao.setDataConclusao(dataConclusao.atStartOfDay());
        manutencao.setDataParada(dataParada);
        manutencao.setStatus(StatusManutencao.CONCLUIDA);

        manutencaoRepository.save(manutencao);
        return manutencao;
    }

    @Transactional
    public Manutencao cancelar(Long id, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new JustificativaObrigatoriaException("O motivo do cancelamento é obrigatório.");
        }
        if (motivo.length() > 255) {
            throw new JustificativaObrigatoriaException("O motivo deve ter no máximo 255 caracteres.");
        }

        Manutencao manutencao = manutencaoRepository.buscarPorIdComTrava(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Manutenção com ID " + id + " não encontrada."));

        if (manutencao.estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException(
                    "Não é possível cancelar manutenção com status: " + manutencao.getStatus()
            );
        }

        // listarPecasUsadas devolve as peças em ordem de id, o que mantém a ordem de travas (manutenção -> peças por id)
        for (PecaUsadaResponseDTO pecaUsada : movimentacaoEstoqueService.listarPecasUsadas(id)) {
            movimentacaoEstoqueService.registrarDevolucao(
                    pecaUsada.pecaId(),
                    id,
                    pecaUsada.saldoDevolvivel(),
                    "Devolução automática por cancelamento da manutenção #" + id
            );
        }

        manutencao.setStatus(StatusManutencao.CANCELADA);
        manutencao.setMotivoCancelamento(motivo);
        manutencaoRepository.save(manutencao);
        return manutencao;
    }
}
