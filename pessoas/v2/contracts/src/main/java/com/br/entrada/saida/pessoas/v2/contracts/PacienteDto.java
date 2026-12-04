package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.UUID;

public record PacienteDto(UUID id, String nome, String cpf, String telefone, String unidade,
                          String andar, String leito, String observacao, String status,
                          String horaEntrada, String horaSaida, Integer limiteSimultaneosAcompanhantes,
                          Integer limiteTotalAcompanhantes, String autorizadoPor) {
}