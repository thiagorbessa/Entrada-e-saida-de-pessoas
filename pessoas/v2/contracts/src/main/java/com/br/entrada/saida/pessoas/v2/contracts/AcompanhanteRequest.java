package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record AcompanhanteRequest(
        @NotBlank String nome,
        @NotBlank @Size(min = 11, max = 14) String cpf,
        String telefone,
        @NotBlank String unidade,
        @NotBlank String andar,
        @NotBlank String leito,
        @NotNull UUID pacienteId) {
}