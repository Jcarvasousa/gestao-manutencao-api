package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.specification.MaquinaSpecification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Ordenacao padrao do endpoint de maquinas: codigo asc (replica o @PageableDefault do controller).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao",
        "spring.jpa.hibernate.ddl-auto=update"
})
class MaquinaOrdenacaoPadraoTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @Test
    void deveOrdenarPorCodigoAsc() {
        String prefixo = "ORD-" + System.nanoTime() + "-";

        Maquina maquinaC = criarMaquina(prefixo + "C");
        Maquina maquinaA = criarMaquina(prefixo + "A");
        Maquina maquinaB = criarMaquina(prefixo + "B");

        Specification<Maquina> specification = Specification.where(MaquinaSpecification.comCodigo(prefixo));

        List<Maquina> resultado = maquinaRepository
                .findAll(specification, PageRequest.of(0, 10, Sort.by("codigo").ascending()))
                .getContent();

        List<Long> idsEsperados = List.of(maquinaA.getId(), maquinaB.getId(), maquinaC.getId());
        List<Long> idsObtidos = resultado.stream().map(Maquina::getId).toList();

        assertEquals(idsEsperados, idsObtidos);
    }

    private Maquina criarMaquina(String codigo) {
        Maquina maquina = new Maquina();
        maquina.setCodigo(codigo);
        maquina.setDescricao("Maquina de teste de ordenacao");
        maquina.setStatus(StatusMaquina.ATIVA);
        return entityManager.persist(maquina);
    }
}
