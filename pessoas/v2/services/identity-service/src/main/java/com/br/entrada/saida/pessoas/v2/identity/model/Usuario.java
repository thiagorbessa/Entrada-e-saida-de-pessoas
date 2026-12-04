package com.br.entrada.saida.pessoas.v2.identity.model;

import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
public class Usuario {
    @Id
    private UUID id = UUID.randomUUID();

    @Column(nullable = false)
    private String nomeCompleto;

    @Column(nullable = false, unique = true)
    private String cpf;

    @Column(nullable = false)
    private String senha;

    @Column(nullable = false)
    private String perfil;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_unidades", joinColumns = @JoinColumn(name = "usuario_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "unidade")
    private Set<Unidade> unidades = new HashSet<>();

    @Column(name = "secret_2fa")
    private String secret2fa;

    @Column(name = "mfa_ativo", nullable = false)
    private boolean mfaAtivo;
}