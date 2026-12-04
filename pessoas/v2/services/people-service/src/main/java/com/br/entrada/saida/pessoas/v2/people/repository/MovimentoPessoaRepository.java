package com.br.entrada.saida.pessoas.v2.people.repository;

import com.br.entrada.saida.pessoas.v2.people.model.MovimentoPessoa;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovimentoPessoaRepository extends JpaRepository<MovimentoPessoa, UUID> {
    boolean existsByPessoaIdAndHoraSaidaIsNull(UUID pessoaId);
    List<MovimentoPessoa> findByHoraSaidaIsNull();
    List<MovimentoPessoa> findByPessoaIdOrderByHoraEntradaDesc(UUID pessoaId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from MovimentoPessoa m where m.pessoa.id = :pessoaId")
    void excluirPorPessoaId(@Param("pessoaId") UUID pessoaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MovimentoPessoa m where m.id = :id")
    Optional<MovimentoPessoa> buscarComBloqueio(@Param("id") UUID id);
}