package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.Set;
import java.util.UUID;

public record ActorContext(UUID userId, String cpf, String name, String profile, Set<String> units) {
    public ActorContext {
        units = units == null ? Set.of() : Set.copyOf(units);
    }
}