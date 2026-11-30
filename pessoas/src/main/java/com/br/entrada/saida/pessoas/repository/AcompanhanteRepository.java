package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Acompanhante;
import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.Unidade;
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
    Optional<Acompanhante> findFirstByCpfAndPacienteIdOrderByHoraEntradaDesc(String cpf, UUID pacienteId);
    @EntityGraph(attributePaths = "paciente")
    List<Acompanhante> findAllByOrderByHoraEntradaDesc();

    @EntityGraph(attributePaths = "paciente")
    List<Acompanhante> findByUnidadeInOrderByHoraEntradaDesc(Set<Unidade> unidades);

    @EntityGraph(attributePaths = {"paciente", "usuarioEntrada", "usuarioSaida"})
    @Query("SELECT a FROM Acompanhante a WHERE a.id = :id")
    Optional<Acompanhante> buscarComRelacoesPorId(@Param("id") UUID id);

    @Modifying
    @Query("UPDATE Acompanhante a SET a.ativo = true WHERE a.ativo IS NULL")
    int atualizarAtivoNullParaTrue();
}