package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.Unidade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PacienteInternadoRepository extends JpaRepository<PacienteInternado, UUID> {
    Optional<PacienteInternado> findByCpf(String cpf);
    boolean existsByCpf(String cpf);
    boolean existsByCpfAndHoraSaidaIsNull(String cpf);
    List<PacienteInternado> findByHoraSaidaIsNullOrderByNomeAsc();
    List<PacienteInternado> findByUnidadeInAndHoraSaidaIsNullOrderByNomeAsc(Set<Unidade> unidades);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query("SELECT p FROM PacienteInternado p WHERE :todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL)")
    Page<PacienteInternado> buscarTodosPaginado(@Param("todos") boolean todos,
                                                @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query("SELECT p FROM PacienteInternado p WHERE p.unidade IN :unidades AND (:todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL))")
    Page<PacienteInternado> buscarPorUnidadesPaginado(@Param("unidades") Set<Unidade> unidades,
                                                      @Param("todos") boolean todos,
                                                      @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query(value = """
        SELECT p FROM PacienteInternado p
        WHERE (:todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL))
          AND (LOWER(p.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.observacao, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.status AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """,
        countQuery = """
        SELECT COUNT(p) FROM PacienteInternado p
        WHERE (:todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL))
          AND (LOWER(p.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.observacao, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.status AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """)
    Page<PacienteInternado> buscarPorTermoPaginado(@Param("termo") String termo,
                                                   @Param("todos") boolean todos,
                                                   @Param("historico") boolean historico, Pageable pageable);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query(value = """
        SELECT p FROM PacienteInternado p
        WHERE p.unidade IN :unidades
          AND (:todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL))
          AND (LOWER(p.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.observacao, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.status AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """,
        countQuery = """
        SELECT COUNT(p) FROM PacienteInternado p
        WHERE p.unidade IN :unidades
          AND (:todos = true OR (:historico = true AND p.horaSaida IS NOT NULL) OR (:historico = false AND p.horaSaida IS NULL))
          AND (LOWER(p.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.cpf) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.telefone, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.andar) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(p.leito) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(COALESCE(p.observacao, '')) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.unidade AS string)) LIKE LOWER(CONCAT('%', :termo, '%'))
           OR LOWER(CAST(p.status AS string)) LIKE LOWER(CONCAT('%', :termo, '%')))
        """)
    Page<PacienteInternado> buscarPorTermoEUnidadesPaginado(@Param("termo") String termo,
                                                            @Param("unidades") Set<Unidade> unidades,
                                                            @Param("todos") boolean todos,
                                                            @Param("historico") boolean historico,
                                                            Pageable pageable);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query("SELECT p FROM PacienteInternado p WHERE p.id = :id")
    Optional<PacienteInternado> buscarComUsuariosPorId(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PacienteInternado p WHERE p.id = :id")
    Optional<PacienteInternado> buscarPorIdComBloqueio(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PacienteInternado p WHERE p.cpf = :cpf")
    Optional<PacienteInternado> buscarPorCpfComBloqueio(@Param("cpf") String cpf);

    @Modifying
    @Query("UPDATE PacienteInternado p SET p.limiteSimultaneosAcompanhantes = 1 WHERE p.limiteSimultaneosAcompanhantes IS NULL")
    int atualizarLimiteSimultaneosNullParaUm();

    @Modifying
    @Query("UPDATE PacienteInternado p SET p.limiteTotalAcompanhantes = 5 WHERE p.limiteTotalAcompanhantes IS NULL")
    int atualizarLimiteTotalNullParaCinco();
}