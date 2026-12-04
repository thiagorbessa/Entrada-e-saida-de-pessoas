package com.br.entrada.saida.pessoas.v2.people.repository;

import com.br.entrada.saida.pessoas.v2.people.model.Pessoa;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PessoaRepository extends JpaRepository<Pessoa, UUID> {
    @Query("select p from Pessoa p where :termo is null or lower(p.nome) like lower(concat('%', :termo, '%')) "
            + "or p.cpf like concat('%', :termo, '%') or lower(p.paciente) like lower(concat('%', :termo, '%'))")
    List<Pessoa> buscar(@Param("termo") String termo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pessoa p where p.id = :id")
    Optional<Pessoa> buscarComBloqueio(@Param("id") UUID id);

    boolean existsByCpfAndIdNot(String cpf, UUID id);
}