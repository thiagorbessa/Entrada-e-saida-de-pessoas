package com.br.entrada.saida.pessoas.v2.people.model;

import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pessoas", indexes = {
        @Index(name = "idx_v2_pessoa_cpf", columnList = "cpf"),
        @Index(name = "idx_v2_pessoa_unidade", columnList = "unidade")
})
@Getter
@Setter
@NoArgsConstructor
public class Pessoa {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    @Column(nullable = false, columnDefinition = "BIGINT NOT NULL DEFAULT 0")
    private long version;

    @Column(length = 11)
    private String cpf;

    @Column(length = 20)
    private String identidade;

    @Column(nullable = false)
    private String nome;

    private String telefone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Unidade unidade;

    @Column(nullable = false)
    private String setor;

    @Column(nullable = false)
    private String andar;

    @Column(nullable = false)
    private String paciente;

    @Column(length = 255)
    private String observacao;

    @Column(name = "usuario_id")
    private UUID usuarioResponsavelId;

    @Column(name = "usuario_responsavel_nome")
    private String usuarioResponsavelNome;

    @Column(name = "usuario_responsavel_cpf")
    private String usuarioResponsavelCpf;
}