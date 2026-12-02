package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByCpf(String cpf);

    @EntityGraph(attributePaths = "unidades")
    @Query("SELECT u FROM Usuario u WHERE u.cpf = :cpf")
    Optional<Usuario> buscarPorCpfComUnidades(@Param("cpf") String cpf);

    @EntityGraph(attributePaths = "unidades")
    @Query("SELECT u FROM Usuario u WHERE u.id = :id")
    Optional<Usuario> buscarPorIdComUnidades(@Param("id") UUID id);

    @EntityGraph(attributePaths = "unidades")
    @Query("SELECT u FROM Usuario u")
    List<Usuario> buscarTodosComUnidades();

    @EntityGraph(attributePaths = "unidades")
    @Query("SELECT u FROM Usuario u WHERE u.perfil = :perfil")
    List<Usuario> buscarPorPerfilComUnidades(@Param("perfil") String perfil);

    boolean existsByCpf(String cpf);
}