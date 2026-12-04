package com.br.entrada.saida.pessoas.v2.contracts;

import java.util.Locale;

public enum Unidade {
    HC1,
    HC2,
    HC3,
    HC4,
    COAD,
    MP,
    CPQ,
    DIPAT;

    public static Unidade from(String value) {
        if (value == null) throw new IllegalArgumentException("Unidade inválida.");
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unidade inválida.");
        }
    }
}