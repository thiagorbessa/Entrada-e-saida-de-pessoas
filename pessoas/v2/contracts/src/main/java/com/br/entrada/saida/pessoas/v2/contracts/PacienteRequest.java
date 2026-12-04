package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record PacienteRequest(
        @NotBlank String nome,
        @NotBlank String cpf,
        String telefone,
        @NotBlank String unidade,
        @NotBlank String andar,
        @NotBlank String leito,
        String observacao,
        @Min(0) Integer limiteSimultaneosAcompanhantes,
        @Min(0) Integer limiteTotalAcompanhantes,
        String autorizadoPor) {
}