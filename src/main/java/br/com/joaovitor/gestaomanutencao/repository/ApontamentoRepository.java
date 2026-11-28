package br.com.joaovitor.gestaomanutencao.repository;

import br.com.joaovitor.gestaomanutencao.model.Apontamento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ApontamentoRepository extends JpaRepository<Apontamento, Long> {

    boolean existsByManutencaoId(Long manutencaoId);

    boolean existsByServicoTerceiroId(Long servicoTerceiroId);

    void deleteByServicoTerceiroId(Long servicoTerceiroId);

    @EntityGraph(attributePaths = {"tecnico", "servicoTerceiro"})
    List<Apontamento> findByManutencaoId(Long manutencaoId);

    @EntityGraph(attributePaths = {"tecnico", "servicoTerceiro"})
    Optional<Apontamento> findByIdAndManutencaoId(Long id, Long manutencaoId);

    @Query("""
            SELECT a FROM Apontamento a
            WHERE a.manutencao.tipo = br.com.joaovitor.gestaomanutencao.model.TipoManutencao.CORRETIVA
              AND a.manutencao.status = br.com.joaovitor.gestaomanutencao.model.StatusManutencao.CONCLUIDA
            """)
    List<Apontamento> buscarApontamentosDeCorretivasConcluidas();

    @EntityGraph(attributePaths = "tecnico")
    @Query("""
            SELECT a FROM Apontamento a
            WHERE a.tecnico IS NOT NULL
              AND a.manutencao.status = br.com.joaovitor.gestaomanutencao.model.StatusManutencao.CONCLUIDA
              AND MONTH(a.manutencao.dataConclusao) = :mes
              AND YEAR(a.manutencao.dataConclusao) = :ano
            """)
    List<Apontamento> buscarApontamentosDeTecnicoConcluidosPorMesEAno(
            @Param("mes") Integer mes,
            @Param("ano") Integer ano
    );

    @EntityGraph(attributePaths = "tecnico")
    @Query("""
            SELECT a FROM Apontamento a
            WHERE a.tecnico IS NOT NULL
              AND a.manutencao.status = br.com.joaovitor.gestaomanutencao.model.StatusManutencao.CONCLUIDA
              AND a.manutencao.maquina.id = :maquinaId
              AND MONTH(a.manutencao.dataConclusao) = :mes
              AND YEAR(a.manutencao.dataConclusao) = :ano
            """)
    List<Apontamento> buscarApontamentosDeTecnicoConcluidosPorMaquinaMesEAno(
            @Param("maquinaId") Long maquinaId,
            @Param("mes") Integer mes,
            @Param("ano") Integer ano
    );

    @EntityGraph(attributePaths = "tecnico")
    @Query("""
            SELECT a FROM Apontamento a
            WHERE a.tecnico IS NOT NULL
              AND a.manutencao.status = br.com.joaovitor.gestaomanutencao.model.StatusManutencao.CONCLUIDA
              AND a.manutencao.maquina.id = :maquinaId
              AND YEAR(a.manutencao.dataConclusao) = :ano
            """)
    List<Apontamento> buscarApontamentosDeTecnicoConcluidosPorMaquinaEAno(
            @Param("maquinaId") Long maquinaId,
            @Param("ano") Integer ano
    );

    @EntityGraph(attributePaths = "tecnico")
    @Query("""
            SELECT a FROM Apontamento a
            WHERE a.tecnico IS NOT NULL
              AND a.manutencao.status = br.com.joaovitor.gestaomanutencao.model.StatusManutencao.CONCLUIDA
              AND a.manutencao.maquina.id = :maquinaId
            """)
    List<Apontamento> buscarApontamentosDeTecnicoConcluidosPorMaquinaTotal(@Param("maquinaId") Long maquinaId);
}
