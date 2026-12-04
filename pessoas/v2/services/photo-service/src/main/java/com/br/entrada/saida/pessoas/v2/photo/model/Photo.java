package com.br.entrada.saida.pessoas.v2.photo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "fotos_cadastro", uniqueConstraints = {
        @UniqueConstraint(name = "uk_foto_tipo_cpf", columnNames = {"tipo", "cpf"})
})
@Getter
@Setter
@NoArgsConstructor
public class Photo {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private PhotoType type;

    @Column(name = "cpf", nullable = false, length = 11)
    private String cpf;

    @Column(name = "nome_arquivo", nullable = false, length = 64)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 30)
    private String contentType;

    @Lob
    @Column(name = "conteudo", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] content;
}