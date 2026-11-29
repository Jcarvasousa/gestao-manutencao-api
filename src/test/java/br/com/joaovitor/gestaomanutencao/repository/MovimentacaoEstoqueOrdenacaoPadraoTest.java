package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.MovimentacaoEstoque;
import br.com.joaovitor.gestaomanutencao.model.Peca;
import br.com.joaovitor.gestaomanutencao.model.TipoMovimentacao;
import br.com.joaovitor.gestaomanutencao.model.UnidadeMedida;
import br.com.joaovitor.gestaomanutencao.specification.MovimentacaoEstoqueSpecification;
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
 * Ordenacao padrao do endpoint de movimentacoes de estoque: dataHora desc, desempate id desc
 * (replica o @PageableDefault do controller).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao",
        "spring.jpa.hibernate.ddl-auto=update"
})
class MovimentacaoEstoqueOrdenacaoPadraoTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;

    @Test
    void deveOrdenarPorDataHoraDescComDesempatePorIdDesc() {
        Peca peca = criarPeca();
        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime dataComDesempate = agora.minusDays(1);

        MovimentacaoEstoque antiga = criarMovimentacao(peca, agora.minusDays(5));
        MovimentacaoEstoque recente = criarMovimentacao(peca, agora);
        MovimentacaoEstoque mesmaData1 = criarMovimentacao(peca, dataComDesempate);
        MovimentacaoEstoque mesmaData2 = criarMovimentacao(peca, dataComDesempate);

        Specification<MovimentacaoEstoque> specification =
                Specification.where(MovimentacaoEstoqueSpecification.comPecaId(peca.getId()));

        List<MovimentacaoEstoque> resultado = movimentacaoEstoqueRepository
                .findAll(specification, PageRequest.of(0, 10, Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"))))
                .getContent();

        List<Long> idsEsperados = List.of(
                recente.getId(),
                mesmaData2.getId(),
                mesmaData1.getId(),
                antiga.getId()
        );
        List<Long> idsObtidos = resultado.stream().map(MovimentacaoEstoque::getId).toList();

        assertEquals(idsEsperados, idsObtidos);
    }

    private MovimentacaoEstoque criarMovimentacao(Peca peca, LocalDateTime dataHora) {
        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque();
        movimentacao.setPeca(peca);
        movimentacao.setTipo(TipoMovimentacao.ENTRADA);
        movimentacao.setQuantidade(1);
        MovimentacaoEstoque salva = entityManager.persist(movimentacao);
        entityManager.flush();

        entityManager.getEntityManager()
                .createQuery("UPDATE MovimentacaoEstoque m SET m.dataHora = :data WHERE m.id = :id")
                .setParameter("data", dataHora)
                .setParameter("id", salva.getId())
                .executeUpdate();
        entityManager.getEntityManager().clear();

        return salva;
    }

    private Peca criarPeca() {
        Peca peca = new Peca();
        peca.setCodigo("PECA-ORD-" + System.nanoTime());
        peca.setNome("Peca de teste de ordenacao");
        peca.setUnidadeMedida(UnidadeMedida.UN);
        peca.setQuantidadeAtual(10);
        return entityManager.persist(peca);
    }
}
