package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PessoaRequest(
        @NotBlank String nome,
        @NotBlank @Size(min = 11, max = 14) String cpf,
        String identidade,
        String telefone,
        @NotBlank String unidade,
        @NotBlank String setor,
        @NotBlank String andar,
        @NotBlank String paciente,
        String observacao) {
}