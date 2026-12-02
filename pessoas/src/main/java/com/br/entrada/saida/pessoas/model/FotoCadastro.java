package com.br.entrada.saida.pessoas.model;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "fotos_cadastro", uniqueConstraints = {
        @UniqueConstraint(name = "uk_foto_tipo_cpf", columnNames = {"tipo", "cpf"})
})
@Getter
@Setter
@NoArgsConstructor
public class FotoCadastro {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoFotoCadastro tipo;

    @Column(name = "cpf", nullable = false, length = 11)
    private String cpf;

    @Column(name = "nome_arquivo", nullable = false, length = 64)
    private String nomeArquivo;

    @Column(name = "content_type", nullable = false, length = 30)
    private String contentType;

    @Lob
    @Column(name = "conteudo", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] conteudo;
}