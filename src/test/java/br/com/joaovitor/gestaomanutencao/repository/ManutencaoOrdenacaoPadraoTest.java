package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.Setor;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import br.com.joaovitor.gestaomanutencao.specification.ManutencaoSpecification;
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
 * Ordenacao padrao: ABERTA primeiro; depois dataAbertura desc; desempate id desc.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao",
        "spring.jpa.hibernate.ddl-auto=update"
})
class ManutencaoOrdenacaoPadraoTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Test
    void deveOrdenarAbertasPrimeiroDepoisDataAberturaDescComDesempatePorIdDesc() {
        Maquina maquina = criarMaquina();
        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime dataComDesempate = agora.minusDays(2);

        Manutencao concluidaAntiga = criarManutencao(maquina, StatusManutencao.CONCLUIDA, agora.minusDays(10));
        Manutencao concluidaRecente = criarManutencao(maquina, StatusManutencao.CONCLUIDA, agora.minusDays(1));
        Manutencao abertaAntiga = criarManutencao(maquina, StatusManutencao.ABERTA, agora.minusDays(5));
        Manutencao abertaMesmaData1 = criarManutencao(maquina, StatusManutencao.ABERTA, dataComDesempate);
        Manutencao abertaMesmaData2 = criarManutencao(maquina, StatusManutencao.ABERTA, dataComDesempate);

        Specification<Manutencao> specification = Specification.where(ManutencaoSpecification.comMaquinaId(maquina.getId()))
                .and(ManutencaoSpecification.ordenacaoPadrao());

        List<Manutencao> resultado = manutencaoRepository
                .findAll(specification, PageRequest.of(0, 10, Sort.unsorted()))
                .getContent();

        List<Long> idsEsperados = List.of(
                Math.max(abertaMesmaData1.getId(), abertaMesmaData2.getId()),
                Math.min(abertaMesmaData1.getId(), abertaMesmaData2.getId()),
                abertaAntiga.getId(),
                concluidaRecente.getId(),
                concluidaAntiga.getId()
        );

        List<Long> idsObtidos = resultado.stream().map(Manutencao::getId).toList();

        assertEquals(idsEsperados, idsObtidos);
    }

    private void forcarDataAbertura(Long id, LocalDateTime dataAbertura) {
        entityManager.getEntityManager()
                .createQuery("UPDATE Manutencao m SET m.dataAbertura = :data WHERE m.id = :id")
                .setParameter("data", dataAbertura)
                .setParameter("id", id)
                .executeUpdate();
        entityManager.getEntityManager().clear();
    }

    private Maquina criarMaquina() {
        Setor setor = new Setor();
        setor.setNome("Setor Ordenacao " + System.nanoTime());
        setor.setAtivo(true);
        entityManager.persist(setor);

        Maquina maquina = new Maquina();
        maquina.setCodigo("MAQ-ORD-" + System.nanoTime());
        maquina.setDescricao("Maquina de teste de ordenacao");
        maquina.setSetor(setor);
        maquina.setStatus(StatusMaquina.ATIVA);
        return entityManager.persist(maquina);
    }

    private Manutencao criarManutencao(Maquina maquina, StatusManutencao status, LocalDateTime dataAbertura) {
        Manutencao manutencao = new Manutencao();
        manutencao.setMaquina(maquina);
        manutencao.setProblemaDescricao("Problema de teste");
        manutencao.setTipo(TipoManutencao.CORRETIVA);
        manutencao.setStatus(status);
        Manutencao salva = entityManager.persist(manutencao);
        entityManager.flush();
        forcarDataAbertura(salva.getId(), dataAbertura);
        salva.setDataAbertura(dataAbertura);
        return salva;
    }
}
