package com.br.entrada.saida.pessoas.v2.identity.repository;

import com.br.entrada.saida.pessoas.v2.identity.model.Usuario;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    Optional<Usuario> findByCpf(String cpf);
    boolean existsByCpf(String cpf);
}