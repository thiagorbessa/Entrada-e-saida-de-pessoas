package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.Locale;

public enum StatusInternacao {
    INTERNADO,
    ALTA,
    OBITO;

    public static StatusInternacao from(String value) {
        if (value == null) throw new IllegalArgumentException("Status de internação inválido.");
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Status de internação inválido.");
        }
    }
}