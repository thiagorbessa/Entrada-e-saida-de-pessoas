package com.br.entrada.saida.pessoas.v2.contracts;

public record LoginResult(boolean autenticado, boolean mfaNecessario, ActorContext usuario, String mensagem) {
}