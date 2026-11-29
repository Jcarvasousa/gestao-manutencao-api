package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.Peca;
import br.com.joaovitor.gestaomanutencao.model.SolicitacaoCompra;
import br.com.joaovitor.gestaomanutencao.model.UnidadeMedida;
import br.com.joaovitor.gestaomanutencao.specification.SolicitacaoCompraSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Ordenacao padrao do endpoint de solicitacoes de compra: dataSolicitacao desc, desempate id desc
 * (replica o @PageableDefault do controller).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao",
        "spring.jpa.hibernate.ddl-auto=update"
})
class SolicitacaoCompraOrdenacaoPadraoTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private SolicitacaoCompraRepository solicitacaoCompraRepository;

    @Test
    void deveOrdenarPorDataSolicitacaoDescComDesempatePorIdDesc() {
        Peca peca = criarPeca();
        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime dataComDesempate = agora.minusDays(1);

        SolicitacaoCompra antiga = criarSolicitacao(peca, agora.minusDays(5));
        SolicitacaoCompra recente = criarSolicitacao(peca, agora);
        SolicitacaoCompra mesmaData1 = criarSolicitacao(peca, dataComDesempate);
        SolicitacaoCompra mesmaData2 = criarSolicitacao(peca, dataComDesempate);

        Specification<SolicitacaoCompra> specification =
                Specification.where(SolicitacaoCompraSpecification.comPecaId(peca.getId()));

        List<SolicitacaoCompra> resultado = solicitacaoCompraRepository
                .findAll(specification, PageRequest.of(0, 10, Sort.by(Sort.Order.desc("dataSolicitacao"), Sort.Order.desc("id"))))
                .getContent();

        List<Long> idsEsperados = List.of(
                recente.getId(),
                mesmaData2.getId(),
                mesmaData1.getId(),
                antiga.getId()
        );
        List<Long> idsObtidos = resultado.stream().map(SolicitacaoCompra::getId).toList();

        assertEquals(idsEsperados, idsObtidos);
    }

    private SolicitacaoCompra criarSolicitacao(Peca peca, LocalDateTime dataSolicitacao) {
        SolicitacaoCompra solicitacao = new SolicitacaoCompra();
        solicitacao.setPeca(peca);
        solicitacao.setQuantidadeNecessaria(1);
        SolicitacaoCompra salva = entityManager.persist(solicitacao);
        entityManager.flush();

        entityManager.getEntityManager()
                .createQuery("UPDATE SolicitacaoCompra s SET s.dataSolicitacao = :data WHERE s.id = :id")
                .setParameter("data", dataSolicitacao)
                .setParameter("id", salva.getId())
                .executeUpdate();
        entityManager.getEntityManager().clear();

        return salva;
    }

    private Peca criarPeca() {
        Peca peca = new Peca();
        peca.setCodigo("PECA-SC-ORD-" + System.nanoTime());
        peca.setNome("Peca de teste de ordenacao");
        peca.setUnidadeMedida(UnidadeMedida.UN);
        peca.setQuantidadeAtual(10);
        return entityManager.persist(peca);
    }
}
