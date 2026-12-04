package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String cpf, @NotBlank String senha, String codigoMfa) {
}