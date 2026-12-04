package com.br.entrada.saida.pessoas.v2.hospitalization.repository;

import com.br.entrada.saida.pessoas.v2.hospitalization.model.Acompanhante;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcompanhanteRepository extends JpaRepository<Acompanhante, UUID> {
    @EntityGraph(attributePaths = "paciente")
    List<Acompanhante> findByPacienteIdOrderByHoraEntradaDesc(UUID pacienteId);

    @EntityGraph(attributePaths = "paciente")
    List<Acompanhante> findAllByOrderByHoraEntradaDesc();

    long countByPacienteIdAndAtivoTrue(UUID pacienteId);
    long countByPacienteIdAndAtivoTrueAndHoraSaidaIsNull(UUID pacienteId);
    boolean existsByCpfAndHoraSaidaIsNull(String cpf);
    boolean existsByCpfAndHoraSaidaIsNullAndIdNot(String cpf, UUID id);
}