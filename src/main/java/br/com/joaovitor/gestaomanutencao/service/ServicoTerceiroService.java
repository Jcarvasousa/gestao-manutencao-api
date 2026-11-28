package br.com.joaovitor.gestaomanutencao.service;

import br.com.joaovitor.gestaomanutencao.exception.ManutencaoNaoEstaAbertaException;
import br.com.joaovitor.gestaomanutencao.exception.RecursoNaoEncontradoException;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.ServicoTerceiro;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ServicoTerceiroService {

    private final ServicoTerceiroRepository servicoTerceiroRepository;
    private final ManutencaoRepository manutencaoRepository;
    private final ApontamentoRepository apontamentoRepository;

    public ServicoTerceiroService(
            ServicoTerceiroRepository servicoTerceiroRepository,
            ManutencaoRepository manutencaoRepository,
            ApontamentoRepository apontamentoRepository
    ) {
        this.servicoTerceiroRepository = servicoTerceiroRepository;
        this.manutencaoRepository = manutencaoRepository;
        this.apontamentoRepository = apontamentoRepository;
    }

    @Transactional
    public ServicoTerceiro criar(Long manutencaoId, BigDecimal valor, String descricao, String fornecedor) {
        Manutencao manutencao = manutencaoRepository.buscarPorIdComTrava(manutencaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Manutenção com ID " + manutencaoId + " não encontrada."
                ));

        if (manutencao.estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException(
                    "Não é possível adicionar serviço de terceiro a manutenção com status: " + manutencao.getStatus()
            );
        }

        ServicoTerceiro servicoTerceiro = new ServicoTerceiro();
        servicoTerceiro.setManutencao(manutencao);
        servicoTerceiro.setValor(valor);
        servicoTerceiro.setDescricao(descricao);
        servicoTerceiro.setFornecedor(fornecedor);

        servicoTerceiroRepository.save(servicoTerceiro);
        return servicoTerceiro;
    }

    @Transactional
    public ServicoTerceiro atualizar(Long id, BigDecimal valor, String descricao, String fornecedor, String observacao) {
        ServicoTerceiro servicoTerceiro = buscarOuFalhar(id);

        if (servicoTerceiro.getManutencao().estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException(
                    "Não é possível alterar serviço de terceiro de manutenção com status: "
                            + servicoTerceiro.getManutencao().getStatus()
            );
        }

        if (valor != null) {
            servicoTerceiro.setValor(valor);
        }
        if (descricao != null) {
            servicoTerceiro.setDescricao(descricao);
        }
        if (fornecedor != null) {
            servicoTerceiro.setFornecedor(fornecedor);
        }
        servicoTerceiro.setObservacao(observacao);

        servicoTerceiroRepository.save(servicoTerceiro);
        return servicoTerceiro;
    }

    @Transactional
    public void excluir(Long id) {
        ServicoTerceiro servicoTerceiro = buscarOuFalhar(id);

        if (servicoTerceiro.getManutencao().estaFinalizada()) {
            throw new ManutencaoNaoEstaAbertaException(
                    "Não é possível remover serviço de terceiro de manutenção com status: "
                            + servicoTerceiro.getManutencao().getStatus()
            );
        }

        apontamentoRepository.deleteByServicoTerceiroId(id);
        servicoTerceiroRepository.delete(servicoTerceiro);
    }

    private ServicoTerceiro buscarOuFalhar(Long id) {
        return servicoTerceiroRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Serviço de terceiro com ID " + id + " não encontrado."
                ));
    }
}
