package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.FotoCadastro;
import com.br.entrada.saida.pessoas.model.TipoFotoCadastro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FotoCadastroRepository extends JpaRepository<FotoCadastro, UUID> {

    Optional<FotoCadastro> findByTipoAndCpf(TipoFotoCadastro tipo, String cpf);
}