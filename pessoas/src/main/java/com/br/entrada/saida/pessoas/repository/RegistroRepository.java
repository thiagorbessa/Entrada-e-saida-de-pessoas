package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Registro;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RegistroRepository extends JpaRepository<Registro, UUID> {

    boolean existsByPessoaIdAndHoraSaidaIsNull(UUID pessoaId);

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    Optional<Registro> findByPessoaIdAndHoraSaidaIsNull(UUID pessoaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Registro r WHERE r.id = :id")
    Optional<Registro> findByIdComBloqueio(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"pessoa", "usuarioEntrada", "usuarioSaida"})
    List<Registro> findByHoraSaidaIsNull();

    // Método paginado para buscar o histórico de registros da pessoa ordenado do mais recente para o mais antigo

    @EntityGraph(attributePaths = {"usuarioEntrada", "usuarioSaida"})
    Page<Registro> findByPessoaIdOrderByHoraEntradaDesc(UUID pessoaId, Pageable pageable);

    // Método para buscar o último registro cadastrado da pessoa (aberto ou fechado)
    Optional<Registro> findFirstByPessoaIdOrderByHoraEntradaDesc(UUID pessoaId);

    @EntityGraph(attributePaths = {"pessoa", "usuarioEntrada", "usuarioSaida"})
    @Query("""
        SELECT r FROM Registro r
        WHERE r.pessoa.id IN :pessoaIds
          AND r.horaEntrada = (
              SELECT MAX(r2.horaEntrada) FROM Registro r2 WHERE r2.pessoa.id = r.pessoa.id
          )
        """)
    List<Registro> buscarUltimosRegistrosPorPessoas(@Param("pessoaIds") List<UUID> pessoaIds);

}