package com.br.entrada.saida.pessoas.v2.photo.api;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class PhotoExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> dadosInvalidos(IllegalArgumentException exception) {
        return Map.of("erro", exception.getMessage() == null ? "Imagem inválida." : exception.getMessage());
    }
}