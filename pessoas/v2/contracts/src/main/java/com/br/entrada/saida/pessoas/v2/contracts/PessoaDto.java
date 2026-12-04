package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.UUID;

public record PessoaDto(UUID id, UUID movimentoId, String cpf, String identidade, String nome, String telefone,
                        String unidade, String setor, String andar, String paciente,
                        String observacao, String horaEntrada, String horaSaida) {
}