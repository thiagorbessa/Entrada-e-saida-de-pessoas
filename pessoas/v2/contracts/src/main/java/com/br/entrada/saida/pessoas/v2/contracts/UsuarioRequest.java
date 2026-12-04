package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record UsuarioRequest(@NotBlank String nomeCompleto,
                             @NotBlank @Size(min = 11, max = 14) String cpf,
                             @Size(min = 12, max = 100) String senha,
                             @NotBlank String perfil,
                             Set<String> unidades) {
}