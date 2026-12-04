package com.br.entrada.saida.pessoas.v2.hospitalization.repository;

import com.br.entrada.saida.pessoas.v2.hospitalization.model.PacienteInternado;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PacienteRepository extends JpaRepository<PacienteInternado, UUID> {
    @Query("select p from PacienteInternado p where :termo is null or lower(p.nome) like lower(concat('%', :termo, '%')) "
            + "or p.cpf like concat('%', :termo, '%')")
    List<PacienteInternado> buscar(@Param("termo") String termo);
    Optional<PacienteInternado> findByIdAndHoraSaidaIsNull(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PacienteInternado p where p.id = :id and p.horaSaida is null")
    Optional<PacienteInternado> buscarInternadoComBloqueio(@Param("id") UUID id);
    boolean existsByCpfAndIdNot(String cpf, UUID id);
}