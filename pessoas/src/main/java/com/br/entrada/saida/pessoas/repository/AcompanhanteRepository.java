package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Acompanhante;
import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.Unidade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AcompanhanteRepository extends JpaRepository<Acompanhante, UUID> {
    long countByPacienteAndHoraSaidaIsNull(PacienteInternado paciente);
    long countByPacienteAndHoraEntradaBetween(PacienteInternado paciente, LocalDateTime inicioDia, LocalDateTime fimDia);
    long countByPaciente(PacienteInternado paciente);
    long countByPacienteAndAtivoTrue(PacienteInternado paciente);
    boolean existsByCpfAndHoraSaidaIsNull(String cpf);
    List<Acompanhante> findAllByCpf(String cpf);
    Optional<Acompanhante> findFirstByCpfAndPacienteIdOrderByHoraEntradaDesc(String cpf, UUID pacienteId);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query("SELECT a FROM Acompanhante a WHERE :todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL)")
    Page<Acompanhante> buscarTodosPaginado(@Param("todos") boolean todos,
                                           @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    List<Acompanhante> findByHoraSaidaIsNullOrderByHoraEntradaDesc();

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    List<Acompanhante> findByUnidadeInAndHoraSaidaIsNullOrderByHoraEntradaDesc(Set<Unidade> unidades);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query("SELECT a FROM Acompanhante a WHERE a.unidade IN :unidades AND (:todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL))")
    Page<Acompanhante> buscarPorUnidadesPaginado(@Param("unidades") Set<Unidade> unidades,
                                                 @Param("todos") boolean todos,
                                                 @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query(value = """
        SELECT a FROM Acompanhante a
        WHERE (:todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL))
          AND (LOWER(a.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(a.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(a.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """,
        countQuery = """
        SELECT COUNT(a) FROM Acompanhante a
        WHERE (:todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL))
          AND (LOWER(a.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(a.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(a.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """)
    Page<Acompanhante> buscarPorTermoPaginado(@Param("termo") String termo,
                                              @Param("todos") boolean todos,
                                              @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query(value = """
        SELECT a FROM Acompanhante a
        WHERE a.unidade IN :unidades
          AND (:todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL))
          AND (LOWER(a.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(a.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(a.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """,
        countQuery = """
        SELECT COUNT(a) FROM Acompanhante a
        WHERE a.unidade IN :unidades
          AND (:todos = true OR (:historico = true AND a.horaSaida IS NOT NULL) OR (:historico = false AND a.horaSaida IS NULL))
          AND (LOWER(a.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(a.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(a.paciente.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(a.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """)
    Page<Acompanhante> buscarPorTermoEUnidadesPaginado(@Param("termo") String termo,
                                                        @Param("unidades") Set<Unidade> unidades,
                                                        @Param("todos") boolean todos,
                                                        @Param("historico") boolean historico,
                                                        Pageable pageable);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query("SELECT a FROM Acompanhante a WHERE a.id = :id")
    Optional<Acompanhante> buscarComRelacoesPorId(@Param("id") UUID id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Acompanhante a WHERE a.id = :id")
    Optional<Acompanhante> buscarPorIdComBloqueio(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE Acompanhante a SET a.ativo = true WHERE a.ativo IS NULL")
    int atualizarAtivoNullParaTrue();
}