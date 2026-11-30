package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.Setor;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Backlog = manutencoes com status ABERTA (o enum nao tem mais EM_ANDAMENTO/AGUARDANDO_PECA).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao",
        "spring.jpa.hibernate.ddl-auto=update"
})
class ManutencaoRepositoryBacklogTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Test
    void contarBacklogDeveContarApenasAberta() {
        Maquina maquina = criarMaquina();

        criarManutencao(maquina, StatusManutencao.ABERTA);
        criarManutencao(maquina, StatusManutencao.ABERTA);
        criarManutencao(maquina, StatusManutencao.CONCLUIDA);
        criarManutencao(maquina, StatusManutencao.CANCELADA);
        entityManager.flush();

        long antes = manutencaoRepository.contarBacklog();

        criarManutencao(maquina, StatusManutencao.ABERTA);
        entityManager.flush();

        long depois = manutencaoRepository.contarBacklog();

        assertEquals(antes + 1, depois);
    }

    private Maquina criarMaquina() {
        Setor setor = new Setor();
        setor.setNome("Setor Backlog " + System.nanoTime());
        setor.setAtivo(true);
        entityManager.persist(setor);

        Maquina maquina = new Maquina();
        maquina.setCodigo("MAQ-BACKLOG-" + System.nanoTime());
        maquina.setDescricao("Maquina de teste de backlog");
        maquina.setSetor(setor);
        maquina.setStatus(StatusMaquina.ATIVA);
        return entityManager.persist(maquina);
    }

    private void criarManutencao(Maquina maquina, StatusManutencao status) {
        Manutencao manutencao = new Manutencao();
        manutencao.setMaquina(maquina);
        manutencao.setProblemaDescricao("Problema de teste");
        manutencao.setTipo(TipoManutencao.CORRETIVA);
        manutencao.setStatus(status);
        entityManager.persist(manutencao);
    }
}
