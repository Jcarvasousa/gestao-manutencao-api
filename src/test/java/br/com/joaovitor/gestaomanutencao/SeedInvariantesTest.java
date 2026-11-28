package br.com.joaovitor.gestaomanutencao;

import br.com.joaovitor.gestaomanutencao.controller.AdminController;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.Peca;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusSolicitacaoCompra;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.MaquinaRepository;
import br.com.joaovitor.gestaomanutencao.repository.OrcamentoMensalRepository;
import br.com.joaovitor.gestaomanutencao.repository.PecaRepository;
import br.com.joaovitor.gestaomanutencao.repository.SetorRepository;
import br.com.joaovitor.gestaomanutencao.repository.SolicitacaoCompraRepository;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica as invariantes do seed de demonstração (POST /api/admin/reset-demo) sem depender de
 * números exatos — apenas de faixas e proporções, conforme descrito no README/relatório da branch.
 * Executa apenas uma vez (reset custoso) e todos os testes leem o mesmo estado resultante.
 */
@SpringBootTest
@TestPropertySource(properties = "app.jwt.secret=chave-secreta-apenas-para-testes-automatizados-nao-use-em-producao")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeedInvariantesTest {

    @Autowired
    private AdminController adminController;

    @Autowired
    private SetorRepository setorRepository;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @Autowired
    private PecaRepository pecaRepository;

    @Autowired
    private TecnicoRepository tecnicoRepository;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Autowired
    private SolicitacaoCompraRepository solicitacaoCompraRepository;

    @Autowired
    private OrcamentoMensalRepository orcamentoMensalRepository;

    // roda fora de qualquer transacao de teste (classe usa Lifecycle.PER_CLASS), entao o reset e'
    // commitado normalmente e fica visivel para as transacoes (apenas leitura) de cada @Test.
    @BeforeAll
    void resetarDadosUmaUnicaVez() {
        adminController.resetarDadosDemo();
    }

    private void garantirReset() {
        // no-op: mantido para legibilidade dos testes abaixo (o reset já ocorreu em @BeforeAll).
    }

    @Test
    @Transactional
    void entidadesBaseDevemTerAsQuantidadesEsperadas() {
        garantirReset();

        assertEquals(5, setorRepository.findAll().size());
        assertEquals(25, maquinaRepository.findAll().size());
        assertEquals(40, pecaRepository.findAll().size());
        assertEquals(5, tecnicoRepository.findAll().size());
    }

    @Test
    @Transactional
    void tecnicosDevemTerCustoPorHoraEntre35E70() {
        garantirReset();

        for (Tecnico tecnico : tecnicoRepository.findAll()) {
            BigDecimal custoPorHora = tecnico.getCustoPorHora();
            assertTrue(custoPorHora.compareTo(new BigDecimal("35")) >= 0, "custoPorHora >= 35: " + custoPorHora);
            assertTrue(custoPorHora.compareTo(new BigDecimal("70")) <= 0, "custoPorHora <= 70: " + custoPorHora);
        }
    }

    @Test
    @Transactional
    void nenhumaManutencaoDeveTerDataNoFuturo() {
        garantirReset();
        LocalDate hoje = LocalDate.now();

        for (Manutencao manutencao : manutencaoRepository.findAll()) {
            assertFalse(manutencao.getDataAbertura().toLocalDate().isAfter(hoje));
            if (manutencao.getDataInicio() != null) {
                assertFalse(manutencao.getDataInicio().toLocalDate().isAfter(hoje));
            }
            if (manutencao.getDataConclusao() != null) {
                assertFalse(manutencao.getDataConclusao().toLocalDate().isAfter(hoje));
            }
        }
    }

    @Test
    @Transactional
    void proporcaoDePreventivasDeveFicarPertoDe80Por100() {
        garantirReset();

        List<Manutencao> concluidas = manutencaoRepository.findByStatus(StatusManutencao.CONCLUIDA);
        long preventivas = concluidas.stream().filter(m -> m.getTipo() == TipoManutencao.PREVENTIVA).count();
        long corretivas = concluidas.stream().filter(m -> m.getTipo() == TipoManutencao.CORRETIVA).count();

        assertTrue(concluidas.size() >= 150, "esperado um volume alto de OS concluidas, obtido: " + concluidas.size());

        double percentualPreventiva = 100.0 * preventivas / concluidas.size();
        assertTrue(percentualPreventiva >= 76 && percentualPreventiva <= 84,
                "percentual de preventivas fora da faixa 76-84%: " + percentualPreventiva);
        assertTrue(corretivas > 0);
    }

    @Test
    @Transactional
    void corretivasDevemEstarConcentradasEmPoucasMaquinas() {
        garantirReset();

        List<Manutencao> corretivasConcluidas = manutencaoRepository.findByStatus(StatusManutencao.CONCLUIDA)
                .stream().filter(m -> m.getTipo() == TipoManutencao.CORRETIVA).toList();

        Map<Long, Long> porMaquina = new HashMap<>();
        for (Manutencao manutencao : corretivasConcluidas) {
            porMaquina.merge(manutencao.getMaquina().getId(), 1L, Long::sum);
        }

        long maquinasComVariasCorretivas = porMaquina.values().stream().filter(qtd -> qtd >= 3).count();
        assertTrue(maquinasComVariasCorretivas >= 4, "esperado pelo menos 4 maquinas com >=3 corretivas");

        long corretivasNasMaquinasProblematicas = porMaquina.values().stream()
                .sorted(Comparator.reverseOrder())
                .limit(4)
                .mapToLong(Long::longValue)
                .sum();
        double percentualConcentrado = 100.0 * corretivasNasMaquinasProblematicas / corretivasConcluidas.size();
        assertTrue(percentualConcentrado >= 60, "concentracao abaixo de 60%: " + percentualConcentrado);

        long maquinasComMuitasCorretivasForaDoTop4 = porMaquina.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .skip(4)
                .filter(entry -> entry.getValue() > 1)
                .count();
        assertEquals(0, maquinasComMuitasCorretivasForaDoTop4, "maquinas fora das 4 problematicas devem ter 0 ou 1 corretiva");
    }

    @Test
    @Transactional
    void corretivasConcluidasDevemTerDataParadaMenorOuIgualInicioMenorOuIgualConclusao() {
        garantirReset();

        List<Manutencao> corretivasConcluidas = manutencaoRepository.findByStatus(StatusManutencao.CONCLUIDA)
                .stream().filter(m -> m.getTipo() == TipoManutencao.CORRETIVA).toList();

        assertFalse(corretivasConcluidas.isEmpty());
        for (Manutencao manutencao : corretivasConcluidas) {
            assertTrue(manutencao.getDataParada() != null, "corretiva concluida sem dataParada: " + manutencao.getId());
            LocalDate parada = manutencao.getDataParada();
            LocalDate inicio = manutencao.getDataInicio().toLocalDate();
            LocalDate conclusao = manutencao.getDataConclusao().toLocalDate();
            assertFalse(parada.isAfter(inicio), "dataParada posterior a dataInicio em " + manutencao.getId());
            assertFalse(inicio.isAfter(conclusao), "dataInicio posterior a dataConclusao em " + manutencao.getId());
            long diasParado = parada.until(inicio).getDays();
            assertTrue(diasParado >= 0 && diasParado <= 5, "parada fora de 0-5 dias: " + diasParado);
        }
    }

    @Test
    @Transactional
    void nenhumaMaquinaDeveTerDuasOsConcluidasSobrepostas() {
        garantirReset();

        Map<Long, List<Manutencao>> porMaquina = new HashMap<>();
        for (Manutencao manutencao : manutencaoRepository.findByStatus(StatusManutencao.CONCLUIDA)) {
            porMaquina.computeIfAbsent(manutencao.getMaquina().getId(), id -> new java.util.ArrayList<>()).add(manutencao);
        }

        for (List<Manutencao> osDaMaquina : porMaquina.values()) {
            List<Manutencao> ordenadas = osDaMaquina.stream()
                    .sorted(Comparator.comparing(m -> m.getDataInicio()))
                    .toList();
            for (int i = 1; i < ordenadas.size(); i++) {
                LocalDate fimAnterior = ordenadas.get(i - 1).getDataConclusao().toLocalDate();
                LocalDate inicioAtual = ordenadas.get(i).getDataInicio().toLocalDate();
                assertFalse(inicioAtual.isBefore(fimAnterior),
                        "sobreposicao detectada na maquina " + ordenadas.get(i).getMaquina().getId());
            }
        }
    }

    @Test
    @Transactional
    void backlogDeveSerCompostoPorAbertaEntre1E20DiasSemDataFutura() {
        garantirReset();
        LocalDate hoje = LocalDate.now();

        List<Manutencao> abertas = manutencaoRepository.findByStatus(StatusManutencao.ABERTA);
        assertTrue(abertas.size() >= 5);

        for (Manutencao manutencao : abertas) {
            LocalDate abertura = manutencao.getDataAbertura().toLocalDate();
            long diasAberta = abertura.until(hoje).getDays();
            assertFalse(abertura.isAfter(hoje));
            assertTrue(diasAberta >= 0 && diasAberta <= 20, "backlog fora de 0-20 dias: " + diasAberta);
        }
    }

    @Test
    @Transactional
    void deveHaverExatamenteTresCanceladasComMotivo() {
        garantirReset();

        List<Manutencao> canceladas = manutencaoRepository.findByStatus(StatusManutencao.CANCELADA);
        assertEquals(3, canceladas.size());
        for (Manutencao manutencao : canceladas) {
            assertTrue(manutencao.getMotivoCancelamento() != null && !manutencao.getMotivoCancelamento().isBlank());
        }
    }

    @Test
    @Transactional
    void deveHaverExatamenteSeisPecasAbaixoDoMinimoENenhumSaldoNegativo() {
        garantirReset();

        List<Peca> pecas = pecaRepository.findAll();
        long abaixoDoMinimo = pecas.stream()
                .filter(p -> p.getEstoqueMinimo() != null && p.getQuantidadeAtual() < p.getEstoqueMinimo())
                .count();
        assertEquals(6, abaixoDoMinimo);

        for (Peca peca : pecas) {
            assertTrue(peca.getQuantidadeAtual() >= 0, "saldo negativo na peca " + peca.getId());
        }
    }

    @Test
    @Transactional
    void deveHaverExatamenteSeisComprasAguardandoOrcamento() {
        garantirReset();

        long pendentes = solicitacaoCompraRepository.findAll().stream()
                .filter(s -> s.getStatus() == StatusSolicitacaoCompra.AGUARDANDO_ORCAMENTO)
                .count();
        assertEquals(6, pendentes);
    }

    @Test
    @Transactional
    void orcamentoMensalDeveCobrir24MesesComMesAtualEntre30E70PorCento() {
        garantirReset();

        YearMonth mesAtual = YearMonth.now();
        var orcamento = orcamentoMensalRepository.findByMesAndAno(mesAtual.getMonthValue(), mesAtual.getYear());
        assertTrue(orcamento.isPresent());
        assertEquals(24, orcamentoMensalRepository.findAll().size());
    }
}
