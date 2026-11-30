package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.Unidade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PacienteInternadoRepository extends JpaRepository<PacienteInternado, UUID> {
    Optional<PacienteInternado> findByCpf(String cpf);
    boolean existsByCpf(String cpf);
    boolean existsByCpfAndHoraSaidaIsNull(String cpf);
    List<PacienteInternado> findByHoraSaidaIsNullOrderByNomeAsc();
    List<PacienteInternado> findAllByOrderByHoraEntradaDesc();

    List<PacienteInternado> findByUnidadeInOrderByHoraEntradaDesc(Set<Unidade> unidades);
    List<PacienteInternado> findByUnidadeInAndHoraSaidaIsNullOrderByNomeAsc(Set<Unidade> unidades);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    @Query("SELECT p FROM PacienteInternado p WHERE p.id = :id")
    Optional<PacienteInternado> buscarComUsuariosPorId(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE PacienteInternado p SET p.limiteSimultaneosAcompanhantes = 1 WHERE p.limiteSimultaneosAcompanhantes IS NULL")
    int atualizarLimiteSimultaneosNullParaUm();

    @Modifying
    @Query("UPDATE PacienteInternado p SET p.limiteTotalAcompanhantes = 5 WHERE p.limiteTotalAcompanhantes IS NULL")
    int atualizarLimiteTotalNullParaCinco();
}