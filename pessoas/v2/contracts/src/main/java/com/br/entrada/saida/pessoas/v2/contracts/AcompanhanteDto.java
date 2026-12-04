package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.UUID;

public record AcompanhanteDto(UUID id, UUID pacienteId, String pacienteNome, String nome, String cpf,
                              String telefone, String unidade, String andar, String leito,
                              Boolean ativo, String horaEntrada, String horaSaida) {
}