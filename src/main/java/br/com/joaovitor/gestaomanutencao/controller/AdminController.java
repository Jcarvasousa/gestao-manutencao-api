package br.com.joaovitor.gestaomanutencao.controller;

import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import br.com.joaovitor.gestaomanutencao.model.ConfiguracaoImplantacao;
import br.com.joaovitor.gestaomanutencao.model.Maquina;
import br.com.joaovitor.gestaomanutencao.model.Manutencao;
import br.com.joaovitor.gestaomanutencao.model.OrcamentoMensal;
import br.com.joaovitor.gestaomanutencao.model.Peca;
import br.com.joaovitor.gestaomanutencao.model.ServicoTerceiro;
import br.com.joaovitor.gestaomanutencao.model.Setor;
import br.com.joaovitor.gestaomanutencao.model.SolicitacaoCompra;
import br.com.joaovitor.gestaomanutencao.model.StatusManutencao;
import br.com.joaovitor.gestaomanutencao.model.StatusMaquina;
import br.com.joaovitor.gestaomanutencao.model.Tecnico;
import br.com.joaovitor.gestaomanutencao.model.TipoManutencao;
import br.com.joaovitor.gestaomanutencao.model.UnidadeMedida;
import br.com.joaovitor.gestaomanutencao.repository.ApontamentoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ConfiguracaoImplantacaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.ManutencaoRepository;
import br.com.joaovitor.gestaomanutencao.repository.MaquinaRepository;
import br.com.joaovitor.gestaomanutencao.repository.OrcamentoMensalRepository;
import br.com.joaovitor.gestaomanutencao.repository.PecaRepository;
import br.com.joaovitor.gestaomanutencao.repository.ServicoTerceiroRepository;
import br.com.joaovitor.gestaomanutencao.repository.SetorRepository;
import br.com.joaovitor.gestaomanutencao.repository.TecnicoRepository;
import br.com.joaovitor.gestaomanutencao.service.ManutencaoService;
import br.com.joaovitor.gestaomanutencao.service.MovimentacaoEstoqueService;
import br.com.joaovitor.gestaomanutencao.service.SolicitacaoCompraService;
import jakarta.persistence.EntityManager;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Gera uma base de demonstração determinística (datas sempre relativas a "hoje", nunca no futuro).
 * A geração é feita em duas fases: primeiro um PLANO em memória (sem efeitos no banco), depois a
 * MATERIALIZAÇÃO (que cria peças/compras antes das OS para que o estoque nunca fique negativo).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final long SEED = 42L;

    private final EntityManager entityManager;
    private final SetorRepository setorRepository;
    private final MaquinaRepository maquinaRepository;
    private final PecaRepository pecaRepository;
    private final ManutencaoRepository manutencaoRepository;
    private final TecnicoRepository tecnicoRepository;
    private final ApontamentoRepository apontamentoRepository;
    private final ServicoTerceiroRepository servicoTerceiroRepository;
    private final OrcamentoMensalRepository orcamentoMensalRepository;
    private final ConfiguracaoImplantacaoRepository configuracaoImplantacaoRepository;
    private final MovimentacaoEstoqueService movimentacaoEstoqueService;
    private final SolicitacaoCompraService solicitacaoCompraService;
    private final ManutencaoService manutencaoService;

    public AdminController(
            EntityManager entityManager,
            SetorRepository setorRepository,
            MaquinaRepository maquinaRepository,
            PecaRepository pecaRepository,
            ManutencaoRepository manutencaoRepository,
            TecnicoRepository tecnicoRepository,
            ApontamentoRepository apontamentoRepository,
            ServicoTerceiroRepository servicoTerceiroRepository,
            OrcamentoMensalRepository orcamentoMensalRepository,
            ConfiguracaoImplantacaoRepository configuracaoImplantacaoRepository,
            MovimentacaoEstoqueService movimentacaoEstoqueService,
            SolicitacaoCompraService solicitacaoCompraService,
            ManutencaoService manutencaoService
    ) {
        this.entityManager = entityManager;
        this.setorRepository = setorRepository;
        this.maquinaRepository = maquinaRepository;
        this.pecaRepository = pecaRepository;
        this.manutencaoRepository = manutencaoRepository;
        this.tecnicoRepository = tecnicoRepository;
        this.apontamentoRepository = apontamentoRepository;
        this.servicoTerceiroRepository = servicoTerceiroRepository;
        this.orcamentoMensalRepository = orcamentoMensalRepository;
        this.configuracaoImplantacaoRepository = configuracaoImplantacaoRepository;
        this.movimentacaoEstoqueService = movimentacaoEstoqueService;
        this.solicitacaoCompraService = solicitacaoCompraService;
        this.manutencaoService = manutencaoService;
    }

    @PostMapping("/reset-demo")
    @Transactional
    public ResponseEntity<Map<String, String>> resetarDadosDemo() {
        truncarTabelasExistentes();

        // Implantação sempre encerrada no seed (peças já nascem com saldo via compras recebidas).
        ConfiguracaoImplantacao configuracao = new ConfiguracaoImplantacao();
        configuracao.setId(1L);
        configuracao.setImplantacaoAtiva(false);
        configuracaoImplantacaoRepository.save(configuracao);

        LocalDate hoje = LocalDate.now();

        List<Setor> setores = gerarSetores();
        List<Maquina> maquinas = gerarMaquinas(setores);
        List<Peca> pecas = gerarPecas();
        List<Tecnico> tecnicos = gerarTecnicos();

        // Fase 1: plano em memória (nenhum efeito no banco) — determinístico via Random(SEED).
        List<PlanoOs> plano = planejarManutencoes(maquinas, tecnicos, pecas, hoje, new Random(SEED));

        Map<Long, Integer> consumoPorPeca = new HashMap<>();
        Map<Long, LocalDate> primeiroUsoPorPeca = new HashMap<>();
        Map<YearMonth, BigDecimal> realizadoTerceirosPorMes = new HashMap<>();
        for (PlanoOs os : plano) {
            for (ConsumoPeca consumo : os.consumos()) {
                Long pecaId = pecas.get(consumo.indicePeca()).getId();
                consumoPorPeca.merge(pecaId, consumo.quantidade(), Integer::sum);
                primeiroUsoPorPeca.merge(pecaId, os.dataInicio(), (antigo, novo) -> novo.isBefore(antigo) ? novo : antigo);
            }
            if (os.terceiro() != null) {
                realizadoTerceirosPorMes.merge(YearMonth.from(os.dataConclusao()), os.terceiro().valor(), BigDecimal::add);
            }
        }

        // Fase 2: abastece o estoque ANTES de materializar as OS (saldo nunca fica negativo).
        Random randomEstoque = new Random(SEED + 1);
        Map<YearMonth, BigDecimal> realizadoComprasPorMes = gerarEstoqueAPartirDoConsumo(
                pecas, consumoPorPeca, primeiroUsoPorPeca, hoje, randomEstoque
        );
        gerarComprasPendentes(pecas, randomEstoque);

        // Fase 3: materializa as OS (agora o estoque já está disponível para as SAIDAs planejadas).
        materializarManutencoes(plano, maquinas, tecnicos, pecas, hoje, new Random(SEED + 3));

        Random randomOutros = new Random(SEED + 2);
        gerarBacklog(maquinas, hoje, randomOutros);
        gerarCanceladas(maquinas, pecas, hoje, randomOutros);

        Map<YearMonth, BigDecimal> realizadoTotalPorMes = new HashMap<>(realizadoTerceirosPorMes);
        realizadoComprasPorMes.forEach((mes, valor) -> realizadoTotalPorMes.merge(mes, valor, BigDecimal::add));
        preencherMesesSemRealizado(pecas, hoje, realizadoTotalPorMes, randomOutros);
        gerarOrcamentosMensais(hoje, realizadoTotalPorMes, randomOutros);

        return ResponseEntity.ok(Map.of("mensagem", "Dados de demonstracao resetados com sucesso."));
    }

    @SuppressWarnings("unchecked")
    private void truncarTabelasExistentes() {
        List<String> tabelasDesejadas = List.of(
                "movimentacao_estoque", "solicitacao_compra", "apontamento", "manutencao_tecnico",
                "servico_terceiro", "tecnico", "manutencao", "peca", "maquina", "setor",
                "orcamento_mensal", "configuracao_implantacao"
        );
        List<String> tabelasExistentes = entityManager.createNativeQuery(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'"
        ).getResultList();

        List<String> paraTruncar = tabelasDesejadas.stream().filter(tabelasExistentes::contains).toList();
        if (!paraTruncar.isEmpty()) {
            entityManager.createNativeQuery(
                    "TRUNCATE TABLE " + String.join(", ", paraTruncar) + " RESTART IDENTITY CASCADE"
            ).executeUpdate();
        }
    }

    // ------------------------------------------------------------------
    // Setores, maquinas, pecas, tecnicos
    // ------------------------------------------------------------------

    private List<Setor> gerarSetores() {
        List<Setor> setores = new ArrayList<>();
        for (String nome : List.of("Corte e Dobra", "Solda", "Usinagem", "Pintura", "Montagem")) {
            Setor setor = new Setor();
            setor.setNome(nome);
            setor.setAtivo(true);
            setores.add(setorRepository.save(setor));
        }
        return setores;
    }

    // Intervalos (2,4,6,12 meses) ciclados entre as 25 maquinas, cobrindo os 4 valores.
    private static final int[] INTERVALOS_CICLO = {2, 4, 6, 12};

    private List<Maquina> gerarMaquinas(List<Setor> setores) {
        List<String> descricoes = List.of(
                "Guilhotina Hidraulica para corte de chapas de aco", "Prensa Dobradeira CNC 3000mm",
                "Prensa Hidraulica 200T", "Maquina de Corte a Plasma CNC", "Serra Fita Automatica para perfis metalicos",
                "Solda MIG Automatica", "Solda TIG para aco inoxidavel", "Robo de Solda a Ponto",
                "Maquina de Solda por Resistencia", "Cabine de Solda com Exaustao",
                "Torno CNC Romi para usinagem de pecas metalicas", "Fresadora CNC Vertical",
                "Centro de Usinagem 5 Eixos", "Retifica Cilindrica de Precisao", "Furadeira de Bancada Industrial",
                "Cabine de Pintura Eletrostatica", "Estufa de Secagem para Pintura",
                "Linha de Pintura por Imersao (E-coat)", "Pistola de Pintura Automatica CNC",
                "Sistema de Jateamento de Granalha", "Linha de Montagem Automatizada",
                "Esteira Transportadora de Componentes", "Parafusadeira Pneumatica Automatica",
                "Bancada de Montagem com Torquimetro Digital", "Maquina de Teste Funcional de Produtos"
        );

        List<Maquina> maquinas = new ArrayList<>();
        for (int i = 0; i < descricoes.size(); i++) {
            int setorIndex = i / 5;
            String codigo = "MAQ-%03d".formatted(i + 1);
            Maquina maquina = new Maquina();
            maquina.setCodigo(codigo);
            maquina.setDescricao(descricoes.get(i));
            maquina.setSetor(setores.get(setorIndex));
            maquina.setStatus(StatusMaquina.ATIVA);
            maquinas.add(maquinaRepository.save(maquina));
        }
        return maquinas;
    }

    private int intervaloPreventivoDaMaquina(int indiceMaquina) {
        return INTERVALOS_CICLO[indiceMaquina % INTERVALOS_CICLO.length];
    }

    // Indices das 4 maquinas problematicas (concentram as corretivas) e as 10 que recebem 0 ou 1 corretiva isolada.
    private static final int[] MAQUINAS_PROBLEMATICAS = {2, 8, 13, 19};
    private static final int[] MAQUINAS_CORRETIVA_ISOLADA = {0, 3, 6, 9, 11, 14, 16, 18, 21, 24};

    private record PecaSeed(
            String nome, String categoria, UnidadeMedida unidadeMedida, String localizacaoFisica,
            int estoqueMinimo
    ) {
    }

    private List<Peca> gerarPecas() {
        List<PecaSeed> seeds = List.of(
                new PecaSeed("Rolamento 6205", "Rolamentos", UnidadeMedida.UN, "Prateleira A1", 10),
                new PecaSeed("Rolamento 6206", "Rolamentos", UnidadeMedida.UN, "Prateleira A1", 10),
                new PecaSeed("Correia Dentada A47", "Transmissao", UnidadeMedida.UN, "Prateleira B2", 5),
                new PecaSeed("Correia em V B52", "Transmissao", UnidadeMedida.UN, "Prateleira B2", 5),
                new PecaSeed("Oleo Hidraulico ISO 68", "Lubrificantes", UnidadeMedida.L, "Deposito C", 40),
                new PecaSeed("Oleo Hidraulico ISO 32", "Lubrificantes", UnidadeMedida.L, "Deposito C", 30),
                new PecaSeed("Eletrodo de Solda E6013", "Consumiveis de Solda", UnidadeMedida.KG, "Prateleira D1", 15),
                new PecaSeed("Arame de Solda MIG", "Consumiveis de Solda", UnidadeMedida.KG, "Prateleira D1", 15),
                new PecaSeed("Eletrodo de Solda E7018", "Consumiveis de Solda", UnidadeMedida.CAIXA, "Prateleira D2", 8),
                new PecaSeed("Disjuntor Bipolar 32A", "Eletrica", UnidadeMedida.UN, "Armario E1", 8),
                new PecaSeed("Contator Tripolar 25A", "Eletrica", UnidadeMedida.UN, "Armario E1", 6),
                new PecaSeed("Sensor Indutivo M12", "Eletrica", UnidadeMedida.UN, "Armario E1", 6),
                new PecaSeed("Valvula Solenoide 24V", "Pneumatica", UnidadeMedida.UN, "Prateleira F1", 5),
                new PecaSeed("Cilindro Pneumatico 100mm", "Pneumatica", UnidadeMedida.UN, "Prateleira F1", 4),
                new PecaSeed("Filtro de Ar Comprimido", "Pneumatica", UnidadeMedida.UN, "Prateleira F2", 10),
                new PecaSeed("Graxa Industrial Multiuso", "Lubrificantes", UnidadeMedida.KG, "Deposito C", 15),
                new PecaSeed("Parafuso Sextavado M8x30", "Fixadores", UnidadeMedida.CAIXA, "Prateleira G1", 10),
                new PecaSeed("Parafuso Sextavado M10x40", "Fixadores", UnidadeMedida.CAIXA, "Prateleira G1", 10),
                new PecaSeed("Porca Sextavada M8", "Fixadores", UnidadeMedida.CAIXA, "Prateleira G2", 10),
                new PecaSeed("Arruela de Pressao M8", "Fixadores", UnidadeMedida.PACOTE, "Prateleira G2", 8),
                new PecaSeed("Retentor de Oleo 30x47x7", "Vedacao", UnidadeMedida.UN, "Prateleira H1", 8),
                new PecaSeed("Retentor de Oleo 40x62x8", "Vedacao", UnidadeMedida.UN, "Prateleira H1", 8),
                new PecaSeed("Anel O-ring Viton 20mm", "Vedacao", UnidadeMedida.UN, "Prateleira H2", 15),
                new PecaSeed("Massa Epoxi para Vedacao", "Vedacao", UnidadeMedida.SACO, "Prateleira H2", 6),
                new PecaSeed("Mangueira Hidraulica 1/2 polegada", "Hidraulica", UnidadeMedida.M, "Deposito C", 20),
                new PecaSeed("Cabo Eletrico Flexivel 2,5mm2", "Eletrica", UnidadeMedida.M, "Armario E2", 50),
                new PecaSeed("Lona Abrasiva Grao 80", "Abrasivos", UnidadeMedida.M2, "Prateleira I1", 10),
                new PecaSeed("Disco de Corte 7 polegadas", "Abrasivos", UnidadeMedida.CAIXA, "Prateleira I1", 5),
                new PecaSeed("Disco de Desbaste 4.1/2 polegadas", "Abrasivos", UnidadeMedida.UN, "Prateleira I2", 20),
                new PecaSeed("Tinta Esmalte Sintetico Cinza", "Tintas", UnidadeMedida.L, "Deposito Pintura", 12),
                new PecaSeed("Tinta Primer Anticorrosivo", "Tintas", UnidadeMedida.L, "Deposito Pintura", 12),
                new PecaSeed("Solvente Redutor", "Tintas", UnidadeMedida.ML, "Deposito Pintura", 1000),
                new PecaSeed("Bico de Pistola de Pintura", "Pintura", UnidadeMedida.UN, "Prateleira J1", 6),
                new PecaSeed("Rolamento de Esfera 6304", "Rolamentos", UnidadeMedida.UN, "Prateleira A2", 8),
                new PecaSeed("Chaveta Metalica 8x7x40", "Fixadores", UnidadeMedida.UN, "Prateleira G3", 10),
                new PecaSeed("Estopa Industrial", "Consumiveis Gerais", UnidadeMedida.KG, "Deposito Geral", 8),
                new PecaSeed("Fusivel NH Tamanho 00", "Eletrica", UnidadeMedida.UN, "Armario E2", 8),
                new PecaSeed("Lampada Sinalizadora LED 24V", "Eletrica", UnidadeMedida.UN, "Armario E2", 6),
                new PecaSeed("Correia Poly-V", "Transmissao", UnidadeMedida.UN, "Prateleira B3", 5),
                new PecaSeed("Rolamento de Rolo Conico 30205", "Rolamentos", UnidadeMedida.UN, "Prateleira A2", 4)
        );

        List<Peca> pecas = new ArrayList<>();
        for (int i = 0; i < seeds.size(); i++) {
            PecaSeed seed = seeds.get(i);
            Peca peca = new Peca();
            peca.setCodigo("PEC-%03d".formatted(i + 1));
            peca.setNome(seed.nome());
            peca.setCategoria(seed.categoria());
            peca.setUnidadeMedida(seed.unidadeMedida());
            peca.setLocalizacaoFisica(seed.localizacaoFisica());
            peca.setQuantidadeAtual(0);
            peca.setEstoqueMinimo(seed.estoqueMinimo());
            pecas.add(pecaRepository.save(peca));
        }
        return pecas;
    }

    // 6 pecas deliberadamente deixadas abaixo do minimo ao final (indices fixos, todos com estoqueMinimo >= 4).
    private static final Set<Integer> PECAS_ABAIXO_DO_MINIMO = Set.of(1, 9, 12, 18, 27, 38);

    private List<Tecnico> gerarTecnicos() {
        List<BigDecimal> custosPorHoraAlvo = List.of(
                new BigDecimal("35.00"), new BigDecimal("42.00"), new BigDecimal("50.00"),
                new BigDecimal("58.00"), new BigDecimal("70.00")
        );
        List<String> nomes = List.of(
                "Carlos Eduardo Santos", "Roberto Lima Ferreira", "Marcos Paulo Oliveira",
                "Fernanda Souza Almeida", "Juliana Ribeiro Costa"
        );

        List<Tecnico> tecnicos = new ArrayList<>();
        for (int i = 0; i < nomes.size(); i++) {
            BigDecimal cargaHorariaDiaria = new BigDecimal("8");
            BigDecimal horasMensais = cargaHorariaDiaria.multiply(new BigDecimal("22"));
            BigDecimal salarioMensal = custosPorHoraAlvo.get(i).multiply(horasMensais);

            Tecnico tecnico = new Tecnico();
            tecnico.setNome(nomes.get(i));
            tecnico.setSalarioMensal(salarioMensal);
            tecnico.setCargaHorariaDiaria(cargaHorariaDiaria);
            tecnico.setAtivo(true);
            tecnicos.add(tecnicoRepository.save(tecnico));
        }
        return tecnicos;
    }

    // ------------------------------------------------------------------
    // Fase 1: planejamento em memoria (preventivas periodicas + corretivas concentradas)
    // ------------------------------------------------------------------

    private static final List<String> PROBLEMAS_CORRETIVA = List.of(
            "Ruido anormal no rolamento do eixo principal", "Vazamento de oleo hidraulico identificado",
            "Maquina parou de funcionar durante operacao", "Falha no sistema eletrico de comando",
            "Superaquecimento do motor durante uso continuo", "Vibracao excessiva na estrutura da maquina",
            "Sensor de posicao apresentando leitura incorreta", "Correia de transmissao rompida",
            "Painel de controle travando intermitentemente", "Vazamento de ar no sistema pneumatico"
    );

    private static final List<String> PROBLEMAS_PREVENTIVA = List.of(
            "Troca de oleo hidraulico programada", "Lubrificacao geral dos componentes moveis",
            "Inspecao periodica do sistema eletrico", "Verificacao e calibracao de sensores",
            "Substituicao preventiva de correias e filtros", "Manutencao preventiva trimestral programada",
            "Limpeza e inspecao do sistema pneumatico", "Revisao geral conforme plano de manutencao"
    );

    private static final List<String> DESCRICOES_SERVICO = List.of(
            "Substituido componente desgastado, sistema testado e aprovado",
            "Realizada lubrificacao geral e ajuste dos componentes",
            "Corrigido vazamento e reposto nivel de fluido",
            "Peca substituida e maquina testada em vazio e em carga",
            "Reparo eletrico concluido, sistema de comando normalizado",
            "Servico concluido conforme cronograma preventivo",
            "Ajuste mecanico realizado, folga eliminada",
            "Componente recondicionado e reinstalado com sucesso"
    );

    private static final List<String> CONDICOES_SEGURANCA = List.of(
            "Maquina bloqueada e sinalizada (LOTO) durante o servico, EPIs utilizados conforme NR12",
            "Servico realizado com maquina desenergizada e sinalizacao de area, conforme NR12",
            "Procedimento de bloqueio e etiquetagem seguido integralmente, EPIs adequados utilizados",
            "Area isolada durante manutencao, dispositivos de seguranca testados apos o servico"
    );

    private static final List<String> FORNECEDORES_TERCEIRO = List.of(
            "Metal Service Manutencoes Ltda", "TecnoSolda Servicos Industriais",
            "ElexPro Manutencao Eletrica", "Hidraulica Forte Servicos", "Usimaq Retifica e Usinagem"
    );

    private static final List<String> DESCRICOES_TERCEIRO = List.of(
            "Servico especializado de retifica externa", "Calibracao e manutencao de painel eletrico",
            "Solda especializada em liga metalica", "Manutencao hidraulica externa com pecas proprias",
            "Servico terceirizado de balanceamento"
    );

    private record EventoAlvo(LocalDate dataAlvo, boolean corretiva) {
    }

    private record TecnicoDia(int indiceTecnico, LocalDate data, BigDecimal horas) {
    }

    private record TerceiroPlano(BigDecimal valor, String descricao, String fornecedor, LocalDate dataApontamento, BigDecimal horas) {
    }

    private record ConsumoPeca(int indicePeca, int quantidade) {
    }

    private record PlanoOs(
            int indiceMaquina,
            TipoManutencao tipo,
            String problema,
            LocalDate dataAbertura,
            LocalDate dataParada,
            LocalDate dataInicio,
            LocalDate dataConclusao,
            String descricaoServico,
            String condicoesSeguranca,
            boolean maquinaLiberadaParaUso,
            List<TecnicoDia> apontamentos,
            TerceiroPlano terceiro,
            List<ConsumoPeca> consumos
    ) {
    }

    private List<PlanoOs> planejarManutencoes(
            List<Maquina> maquinas, List<Tecnico> tecnicos, List<Peca> pecas, LocalDate hoje, Random random
    ) {
        LocalDate inicioJanela = hoje.minusMonths(24);

        Map<Integer, List<EventoAlvo>> eventosPorMaquina = new LinkedHashMap<>();
        int totalPreventivasAlvo = 0;
        for (int i = 0; i < maquinas.size(); i++) {
            List<EventoAlvo> eventos = new ArrayList<>();
            int intervalo = intervaloPreventivoDaMaquina(i);
            LocalDate cursor = inicioJanela.plusDays(random.nextInt(20));
            while (!cursor.isAfter(hoje)) {
                int jitter = random.nextInt(21) - 10;
                eventos.add(new EventoAlvo(cursor.plusDays(jitter), false));
                totalPreventivasAlvo++;
                cursor = cursor.plusMonths(intervalo);
            }
            eventosPorMaquina.put(i, eventos);
        }

        // C = P/4 faz preventiva/(preventiva+corretiva) = 80% exatamente (alvo: 80% +-2 pontos).
        int totalCorretivasAlvo = Math.max(10, Math.round(totalPreventivasAlvo / 4.0f));

        // >=80% concentrado nas 4 problematicas (minimo exigido e' 60%); o restante cabe nas 10 isoladas
        // (0 ou 1 cada); se sobrar mais do que 10 slots isolados, o excedente volta para as problematicas
        // em vez de ser descartado (descartar quebraria a proporcao 80/20 alvo).
        int porMaquinaProblematica = Math.max(3, Math.round(totalCorretivasAlvo * 0.8f / MAQUINAS_PROBLEMATICAS.length));
        int corretivasAlocadas = porMaquinaProblematica * MAQUINAS_PROBLEMATICAS.length;
        int restantes = Math.max(0, totalCorretivasAlvo - corretivasAlocadas);
        int overflow = Math.max(0, restantes - MAQUINAS_CORRETIVA_ISOLADA.length);
        int isoladasUsadas = Math.min(restantes, MAQUINAS_CORRETIVA_ISOLADA.length);

        for (int p = 0; p < MAQUINAS_PROBLEMATICAS.length; p++) {
            int indice = MAQUINAS_PROBLEMATICAS[p];
            int extra = overflow / MAQUINAS_PROBLEMATICAS.length + (p < overflow % MAQUINAS_PROBLEMATICAS.length ? 1 : 0);
            for (int j = 0; j < porMaquinaProblematica + extra; j++) {
                LocalDate data = inicioJanela.plusDays(random.nextInt((int) (24 * 30.4)));
                eventosPorMaquina.get(indice).add(new EventoAlvo(data, true));
            }
        }
        for (int i = 0; i < isoladasUsadas; i++) {
            int indice = MAQUINAS_CORRETIVA_ISOLADA[i];
            LocalDate data = inicioJanela.plusDays(random.nextInt((int) (24 * 30.4)));
            eventosPorMaquina.get(indice).add(new EventoAlvo(data, true));
        }

        // Preventivas extras (mesma proporcao 4 preventivas : 1 corretiva) para manter o total de OS
        // concluidas em "cerca de 200 a 220"; entram na mesma lista de eventos, logo respeitam o cursor
        // anti-sobreposicao do laco abaixo.
        int totalAlvoAproximado = 210;
        int faltamPreventivas = Math.max(0, totalAlvoAproximado - totalPreventivasAlvo - (porMaquinaProblematica * MAQUINAS_PROBLEMATICAS.length + overflow + isoladasUsadas));
        for (int i = 0; i < faltamPreventivas; i++) {
            int indice = i % maquinas.size();
            LocalDate data = inicioJanela.plusDays(random.nextInt((int) (24 * 30.4)));
            eventosPorMaquina.get(indice).add(new EventoAlvo(data, false));
        }

        List<PlanoOs> plano = new ArrayList<>();
        for (Map.Entry<Integer, List<EventoAlvo>> entry : eventosPorMaquina.entrySet()) {
            int indiceMaquina = entry.getKey();
            List<EventoAlvo> eventos = new ArrayList<>(entry.getValue());
            eventos.sort(Comparator.comparing(EventoAlvo::dataAlvo));

            LocalDate cursor = inicioJanela;
            for (EventoAlvo evento : eventos) {
                LocalDate dataBase = evento.dataAlvo().isBefore(cursor) ? cursor : evento.dataAlvo();

                LocalDate dataParada = null;
                LocalDate dataInicio;
                LocalDate dataConclusao;
                if (evento.corretiva()) {
                    dataParada = dataBase;
                    dataInicio = dataParada.plusDays(random.nextInt(6));
                    dataConclusao = dataInicio.plusDays(random.nextInt(4));
                } else {
                    dataInicio = dataBase;
                    dataConclusao = dataBase;
                }
                if (dataConclusao.isAfter(hoje)) {
                    continue;
                }

                LocalDate dataAberturaCandidata = evento.corretiva() ? dataParada : dataInicio.minusDays(1);
                LocalDate dataAbertura = dataAberturaCandidata.isBefore(inicioJanela) ? dataInicio : dataAberturaCandidata;

                TipoManutencao tipo = evento.corretiva() ? TipoManutencao.CORRETIVA : TipoManutencao.PREVENTIVA;
                List<String> problemas = evento.corretiva() ? PROBLEMAS_CORRETIVA : PROBLEMAS_PREVENTIVA;

                int numeroPessoas = evento.corretiva() ? 1 + random.nextInt(3) : 1;
                List<Integer> indicesTecnicos = escolherIndices(tecnicos.size(), numeroPessoas, random);

                List<TecnicoDia> apontamentos = new ArrayList<>();
                for (LocalDate dia = dataInicio; !dia.isAfter(dataConclusao); dia = dia.plusDays(1)) {
                    for (int indiceTecnico : indicesTecnicos) {
                        BigDecimal horas = evento.corretiva()
                                ? BigDecimal.valueOf(1 + random.nextInt(8))
                                : BigDecimal.valueOf(1 + random.nextInt(4));
                        apontamentos.add(new TecnicoDia(indiceTecnico, dia, horas));
                    }
                }

                TerceiroPlano terceiro = null;
                if (evento.corretiva() && random.nextDouble() < 0.15) {
                    BigDecimal valorNota = BigDecimal.valueOf(400 + random.nextInt(5601));
                    long diasOs = dataInicio.until(dataConclusao).getDays();
                    LocalDate dataApontamentoTerceiro = dataInicio.plusDays(diasOs <= 0 ? 0 : random.nextInt((int) diasOs + 1));
                    terceiro = new TerceiroPlano(
                            valorNota,
                            DESCRICOES_TERCEIRO.get(random.nextInt(DESCRICOES_TERCEIRO.size())),
                            FORNECEDORES_TERCEIRO.get(random.nextInt(FORNECEDORES_TERCEIRO.size())),
                            dataApontamentoTerceiro,
                            BigDecimal.valueOf(1 + random.nextInt(8))
                    );
                }

                List<ConsumoPeca> consumos = new ArrayList<>();
                if (evento.corretiva() && random.nextDouble() < 0.5) {
                    int numeroPecas = 1 + random.nextInt(2);
                    Set<Integer> usadas = new HashSet<>();
                    for (int k = 0; k < numeroPecas; k++) {
                        int indicePeca = random.nextInt(pecas.size());
                        if (usadas.add(indicePeca)) {
                            consumos.add(new ConsumoPeca(indicePeca, 1 + random.nextInt(3)));
                        }
                    }
                }

                plano.add(new PlanoOs(
                        indiceMaquina, tipo, problemas.get(random.nextInt(problemas.size())),
                        dataAbertura, dataParada, dataInicio, dataConclusao,
                        DESCRICOES_SERVICO.get(random.nextInt(DESCRICOES_SERVICO.size())),
                        CONDICOES_SEGURANCA.get(random.nextInt(CONDICOES_SEGURANCA.size())),
                        random.nextDouble() < 0.9,
                        apontamentos, terceiro, consumos
                ));

                cursor = dataConclusao.plusDays(1);
            }
        }

        garantirMinimoNoMesAtual(plano, maquinas.size(), tecnicos.size(), hoje, random);
        return plano;
    }

    // Escolhe a primeira maquina (entre as "qtdMaquinas") sem nenhuma OS planejada cobrindo "data".
    private int escolherMaquinaLivreEm(List<PlanoOs> plano, int qtdMaquinas, LocalDate data, int offset) {
        for (int tentativa = 0; tentativa < qtdMaquinas; tentativa++) {
            int indice = (offset + tentativa) % qtdMaquinas;
            boolean ocupada = plano.stream().anyMatch(os ->
                    os.indiceMaquina() == indice
                            && !data.isBefore(os.dataInicio())
                            && !data.isAfter(os.dataConclusao())
            );
            if (!ocupada) return indice;
        }
        return offset % qtdMaquinas; // 25 maquinas e no maximo poucas OS no dia: nao deveria chegar aqui
    }

    private void garantirMinimoNoMesAtual(List<PlanoOs> plano, int qtdMaquinas, int qtdTecnicos, LocalDate hoje, Random random) {
        YearMonth mesAtual = YearMonth.from(hoje);
        long quantidadeNoMes = plano.stream()
                .filter(os -> YearMonth.from(os.dataConclusao()).equals(mesAtual))
                .count();

        for (long i = quantidadeNoMes; i < 3; i++) {
            int indiceMaquina = escolherMaquinaLivreEm(plano, qtdMaquinas, hoje, (int) i);
            List<TecnicoDia> apontamentos = List.of(
                    new TecnicoDia((int) (i % qtdTecnicos), hoje, BigDecimal.valueOf(1 + random.nextInt(4)))
            );
            plano.add(new PlanoOs(
                    indiceMaquina, TipoManutencao.PREVENTIVA, PROBLEMAS_PREVENTIVA.get(0),
                    hoje, null, hoje, hoje,
                    DESCRICOES_SERVICO.get(0), CONDICOES_SEGURANCA.get(0), true,
                    apontamentos, null, List.of()
            ));
        }
    }

    private List<Integer> escolherIndices(int tamanho, int quantidade, Random random) {
        Set<Integer> indices = new HashSet<>();
        int alvo = Math.min(quantidade, tamanho);
        while (indices.size() < alvo) {
            indices.add(random.nextInt(tamanho));
        }
        return new ArrayList<>(indices);
    }

    // ------------------------------------------------------------------
    // Fase 3: materializacao das OS planejadas (estoque ja disponivel)
    // ------------------------------------------------------------------

    private void materializarManutencoes(
            List<PlanoOs> plano, List<Maquina> maquinas, List<Tecnico> tecnicos, List<Peca> pecas, LocalDate hoje, Random random
    ) {
        for (PlanoOs os : plano) {
            Maquina maquina = maquinas.get(os.indiceMaquina());

            Manutencao manutencao = new Manutencao();
            manutencao.setMaquina(maquina);
            manutencao.setProblemaDescricao(os.problema());
            manutencao.setTipo(os.tipo());
            manutencao = manutencaoRepository.saveAndFlush(manutencao);
            definirDataAberturaHistorica(manutencao, os.dataAbertura().atStartOfDay());

            for (TecnicoDia td : os.apontamentos()) {
                Apontamento apontamento = new Apontamento();
                apontamento.setManutencao(manutencao);
                apontamento.setTecnico(tecnicos.get(td.indiceTecnico()));
                apontamento.setData(td.data());
                apontamento.setHoras(td.horas());
                apontamentoRepository.save(apontamento);
            }

            if (os.terceiro() != null) {
                TerceiroPlano terceiroPlano = os.terceiro();
                ServicoTerceiro servicoTerceiro = new ServicoTerceiro();
                servicoTerceiro.setManutencao(manutencao);
                servicoTerceiro.setValor(terceiroPlano.valor());
                servicoTerceiro.setDescricao(terceiroPlano.descricao());
                servicoTerceiro.setFornecedor(terceiroPlano.fornecedor());
                servicoTerceiroRepository.save(servicoTerceiro);

                Apontamento apontamentoTerceiro = new Apontamento();
                apontamentoTerceiro.setManutencao(manutencao);
                apontamentoTerceiro.setServicoTerceiro(servicoTerceiro);
                apontamentoTerceiro.setData(terceiroPlano.dataApontamento());
                apontamentoTerceiro.setHoras(terceiroPlano.horas());
                apontamentoRepository.save(apontamentoTerceiro);
            }

            for (ConsumoPeca consumo : os.consumos()) {
                Peca peca = pecas.get(consumo.indicePeca());
                movimentacaoEstoqueService.registrarSaida(
                        peca.getId(), manutencao.getId(), consumo.quantidade(),
                        "Peca utilizada durante o servico de manutencao"
                );
            }

            manutencao.setDescricaoServico(os.descricaoServico());
            manutencao.setCondicoesSeguranca(os.condicoesSeguranca());
            manutencao.setMaquinaLiberadaParaUso(os.maquinaLiberadaParaUso());
            manutencao.setDataInicio(os.dataInicio().atStartOfDay());
            manutencao.setDataConclusao(os.dataConclusao().atStartOfDay());
            manutencao.setDataParada(os.dataParada());
            manutencao.setStatus(StatusManutencao.CONCLUIDA);
            manutencaoRepository.save(manutencao);
        }
    }

    // ------------------------------------------------------------------
    // Estoque: pecas nascem zeradas; saldo entra so por compra recebida ANTES do primeiro consumo
    // ------------------------------------------------------------------

    private Map<YearMonth, BigDecimal> gerarEstoqueAPartirDoConsumo(
            List<Peca> pecas,
            Map<Long, Integer> consumoPorPeca,
            Map<Long, LocalDate> primeiroUsoPorPeca,
            LocalDate hoje,
            Random random
    ) {
        Map<YearMonth, BigDecimal> realizadoComprasPorMes = new HashMap<>();
        LocalDate inicioJanela = hoje.minusMonths(24);

        for (int i = 0; i < pecas.size(); i++) {
            Peca peca = pecas.get(i);
            int consumoTotal = consumoPorPeca.getOrDefault(peca.getId(), 0);
            boolean abaixoDoMinimo = PECAS_ABAIXO_DO_MINIMO.contains(i);

            int quantidadeCompra = abaixoDoMinimo
                    ? consumoTotal + Math.max(1, peca.getEstoqueMinimo() - 2)
                    : consumoTotal + Math.max(5, peca.getEstoqueMinimo() * 2);

            LocalDate primeiroUso = primeiroUsoPorPeca.get(peca.getId());
            LocalDate dataRecebimento = primeiroUso != null
                    ? primeiroUso.minusDays(10 + random.nextInt(26))
                    : inicioJanela.plusDays((i * 11) % 700);
            if (dataRecebimento.isBefore(inicioJanela.minusDays(60))) {
                dataRecebimento = inicioJanela.minusDays(60);
            }
            if (dataRecebimento.isAfter(hoje.minusDays(1))) {
                dataRecebimento = hoje.minusDays(1);
            }

            BigDecimal precoUnitario = BigDecimal.valueOf(5 + (i * 7) % 240).setScale(2, RoundingMode.HALF_UP);
            BigDecimal valorOrcamento = precoUnitario.multiply(BigDecimal.valueOf(quantidadeCompra)).setScale(2, RoundingMode.HALF_UP);

            String fornecedor = FORNECEDORES_TERCEIRO.get(i % FORNECEDORES_TERCEIRO.size());
            SolicitacaoCompra solicitacao = solicitacaoCompraService.criar(
                    peca.getId(), null, quantidadeCompra, fornecedor, null
            );
            SolicitacaoCompra recebida = solicitacaoCompraService.marcarComoRecebida(solicitacao.getId(), valorOrcamento);
            definirDataRecebimentoHistorica(recebida, dataRecebimento.atTime(9, 0));

            if (!dataRecebimento.isBefore(inicioJanela)) {
                realizadoComprasPorMes.merge(YearMonth.from(dataRecebimento), valorOrcamento, BigDecimal::add);
            }
        }
        return realizadoComprasPorMes;
    }

    // Garante que todo mes da janela tenha realizado > 0 (compra recebida de pequeno porte), para que o
    // utilizado do orcamento caiba na faixa de 60-115% em todos os meses, inclusive o mes corrente.
    private void preencherMesesSemRealizado(
            List<Peca> pecas, LocalDate hoje, Map<YearMonth, BigDecimal> realizadoTotalPorMes, Random random
    ) {
        YearMonth mesAtual = YearMonth.from(hoje);
        for (int i = 0; i < 24; i++) {
            YearMonth mes = mesAtual.minusMonths(i);
            if (realizadoTotalPorMes.getOrDefault(mes, BigDecimal.ZERO).compareTo(BigDecimal.ZERO) > 0) {
                continue;
            }

            int indicePeca = 3 + ((i * 7) % 30);
            while (PECAS_ABAIXO_DO_MINIMO.contains(indicePeca)) {
                indicePeca = (indicePeca + 1) % pecas.size();
            }
            Peca peca = pecaRepository.findById(pecas.get(indicePeca).getId()).orElseThrow();

            int diaDoMes = mes.equals(mesAtual) ? Math.max(1, hoje.getDayOfMonth() - 1) : Math.min(20, mes.lengthOfMonth());
            LocalDate dataRecebimento = mes.atDay(Math.max(1, diaDoMes));

            // quantidade precisa exceder o saldo atual para nao disparar CompraDesnecessariaException
            int quantidade = peca.getQuantidadeAtual() + 3 + random.nextInt(5);
            BigDecimal precoUnitario = new BigDecimal("30.00");
            BigDecimal valorOrcamento = precoUnitario.multiply(BigDecimal.valueOf(quantidade));

            SolicitacaoCompra solicitacao = solicitacaoCompraService.criar(
                    peca.getId(), null, quantidade, FORNECEDORES_TERCEIRO.get(i % FORNECEDORES_TERCEIRO.size()), null
            );
            SolicitacaoCompra recebida = solicitacaoCompraService.marcarComoRecebida(solicitacao.getId(), valorOrcamento);
            definirDataRecebimentoHistorica(recebida, dataRecebimento.atTime(10, 0));

            realizadoTotalPorMes.merge(mes, valorOrcamento, BigDecimal::add);
        }
    }

    private void gerarComprasPendentes(List<Peca> pecas, Random random) {
        // 6 compras "Aguardando orcamento": pecas distintas, quantidade acima do saldo atual.
        for (int i = 0; i < 6; i++) {
            Peca peca = pecaRepository.findById(pecas.get(pecas.size() - 1 - i).getId()).orElseThrow();
            int quantidade = peca.getQuantidadeAtual() + 10 + random.nextInt(20);
            String fornecedor = FORNECEDORES_TERCEIRO.get(i % FORNECEDORES_TERCEIRO.size());
            solicitacaoCompraService.criar(peca.getId(), null, quantidade, fornecedor, null);
        }
    }

    // ------------------------------------------------------------------
    // Backlog (OS abertas) e canceladas
    // ------------------------------------------------------------------

    private void gerarBacklog(List<Maquina> maquinas, LocalDate hoje, Random random) {
        for (int i = 0; i < 5; i++) {
            Maquina maquina = maquinas.get(random.nextInt(maquinas.size()));
            boolean corretiva = random.nextDouble() < 0.6;
            List<String> problemas = corretiva ? PROBLEMAS_CORRETIVA : PROBLEMAS_PREVENTIVA;

            Manutencao manutencao = new Manutencao();
            manutencao.setMaquina(maquina);
            manutencao.setProblemaDescricao(problemas.get(random.nextInt(problemas.size())));
            manutencao.setTipo(corretiva ? TipoManutencao.CORRETIVA : TipoManutencao.PREVENTIVA);
            manutencao = manutencaoRepository.saveAndFlush(manutencao);

            LocalDateTime dataAbertura = hoje.minusDays(1 + random.nextInt(20)).atStartOfDay();
            definirDataAberturaHistorica(manutencao, dataAbertura);
        }
    }

    private void gerarCanceladas(List<Maquina> maquinas, List<Peca> pecas, LocalDate hoje, Random random) {
        List<String> motivos = List.of(
                "Peca sobressalente indisponivel no fornecedor; servico cancelado e sera reagendado",
                "Maquina substituida antes do inicio do servico",
                "Abertura duplicada por engano; cancelada apos verificacao"
        );

        for (int i = 0; i < 3; i++) {
            Maquina maquina = maquinas.get(random.nextInt(maquinas.size()));
            Manutencao manutencao = new Manutencao();
            manutencao.setMaquina(maquina);
            manutencao.setProblemaDescricao(PROBLEMAS_CORRETIVA.get(random.nextInt(PROBLEMAS_CORRETIVA.size())));
            manutencao.setTipo(TipoManutencao.CORRETIVA);
            manutencao = manutencaoRepository.saveAndFlush(manutencao);

            LocalDateTime dataAbertura = hoje.minusDays(5 + random.nextInt(10)).atStartOfDay();
            definirDataAberturaHistorica(manutencao, dataAbertura);

            Peca pecaComFolga = pecaRepository.findAll().stream()
                    .filter(p -> p.getQuantidadeAtual() >= 5)
                    .skip(i)
                    .findFirst()
                    .orElse(null);
            if (pecaComFolga != null) {
                movimentacaoEstoqueService.registrarSaida(
                        pecaComFolga.getId(), manutencao.getId(), 1, "Peca separada antes do cancelamento da manutencao"
                );
            }

            manutencaoService.cancelar(manutencao.getId(), motivos.get(i));
        }
    }

    // ------------------------------------------------------------------
    // Orcamento mensal: planejado calibrado ao realizado (compras recebidas + servicos de terceiros)
    // ------------------------------------------------------------------

    private void gerarOrcamentosMensais(LocalDate hoje, Map<YearMonth, BigDecimal> realizadoTotalPorMes, Random random) {
        YearMonth mesAtual = YearMonth.from(hoje);
        BigDecimal mediaRealizado = realizadoTotalPorMes.values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(Math.max(1, realizadoTotalPorMes.size())), 2, RoundingMode.HALF_UP);
        if (mediaRealizado.compareTo(BigDecimal.ZERO) == 0) {
            mediaRealizado = new BigDecimal("50000.00");
        }

        int mesesEstourados = 0;
        for (int i = 0; i < 24; i++) {
            YearMonth mes = mesAtual.minusMonths(i);
            BigDecimal realizado = realizadoTotalPorMes.getOrDefault(mes, BigDecimal.ZERO);

            BigDecimal utilizacaoAlvo;
            if (mes.equals(mesAtual)) {
                utilizacaoAlvo = new BigDecimal("0.50");
            } else if (mesesEstourados < 2 && random.nextDouble() < 0.15) {
                utilizacaoAlvo = BigDecimal.valueOf(1.00 + random.nextDouble() * 0.15).setScale(2, RoundingMode.HALF_UP);
                mesesEstourados++;
            } else {
                // Intervalo estritamente abaixo de 100% para nao gerar meses estourados "por acidente"
                // alem dos 1-2 controlados explicitamente acima.
                utilizacaoAlvo = BigDecimal.valueOf(0.65 + random.nextDouble() * 0.33).setScale(2, RoundingMode.HALF_UP);
            }

            BigDecimal baseParaPlanejado = realizado.compareTo(BigDecimal.ZERO) > 0 ? realizado : mediaRealizado;
            BigDecimal valorPlanejado = baseParaPlanejado.divide(utilizacaoAlvo, 2, RoundingMode.HALF_UP);

            OrcamentoMensal orcamento = new OrcamentoMensal();
            orcamento.setMes(mes.getMonthValue());
            orcamento.setAno(mes.getYear());
            orcamento.setValorPlanejado(valorPlanejado);
            orcamentoMensalRepository.save(orcamento);
        }
    }

    // ------------------------------------------------------------------
    // Helpers de data retroativa (colunas updatable=false)
    // ------------------------------------------------------------------

    private void definirDataAberturaHistorica(Manutencao manutencao, LocalDateTime dataAbertura) {
        entityManager.createNativeQuery("UPDATE manutencao SET data_abertura = :dataAbertura WHERE id = :id")
                .setParameter("dataAbertura", dataAbertura)
                .setParameter("id", manutencao.getId())
                .executeUpdate();
        manutencao.setDataAbertura(dataAbertura);
    }

    private void definirDataRecebimentoHistorica(SolicitacaoCompra solicitacao, LocalDateTime dataRecebimento) {
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE solicitacao_compra SET data_recebimento = :data WHERE id = :id")
                .setParameter("data", dataRecebimento)
                .setParameter("id", solicitacao.getId())
                .executeUpdate();
        solicitacao.setDataRecebimento(dataRecebimento);

        entityManager.createNativeQuery(
                        "UPDATE movimentacao_estoque SET data_hora = :data WHERE tipo = 'ENTRADA' AND observacao = :observacao")
                .setParameter("data", dataRecebimento)
                .setParameter("observacao", "Entrada referente à solicitação de compra #" + solicitacao.getId())
                .executeUpdate();
    }
}
