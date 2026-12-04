package com.br.entrada.saida.pessoas.v2.photo.repository;

import com.br.entrada.saida.pessoas.v2.photo.model.Photo;
import com.br.entrada.saida.pessoas.v2.photo.model.PhotoType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PhotoRepository extends JpaRepository<Photo, java.util.UUID> {
    Optional<Photo> findByCpfAndType(String cpf, PhotoType type);
    void deleteByCpfAndType(String cpf, PhotoType type);
}