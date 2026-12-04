package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.Set;
import java.util.UUID;

public record UsuarioDto(UUID id, String nomeCompleto, String cpf, String perfil,
                         Set<String> unidades, boolean mfaAtivo) {
    public UsuarioDto {
        unidades = unidades == null ? Set.of() : Set.copyOf(unidades);
    }
}