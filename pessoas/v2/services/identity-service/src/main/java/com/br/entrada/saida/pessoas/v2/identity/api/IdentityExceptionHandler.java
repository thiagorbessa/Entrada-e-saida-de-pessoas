package com.br.entrada.saida.pessoas.v2.identity.api;

import com.br.entrada.saida.pessoas.v2.identity.service.IdentityService;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class IdentityExceptionHandler {
    @ExceptionHandler(IdentityService.MfaInvalidoException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, String> mfa(IdentityService.MfaInvalidoException exception) { return Map.of("erro", exception.getMessage()); }

    @ExceptionHandler(IdentityService.AuthenticationFailedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, String> autenticacao(IdentityService.AuthenticationFailedException exception) {
        return Map.of("erro", exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> argumento(IllegalArgumentException exception) {
        return Map.of("erro", exception.getMessage() == null ? "Dados inválidos." : exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> estado(IllegalStateException exception) { return Map.of("erro", exception.getMessage()); }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> validacao(MethodArgumentNotValidException exception) {
        return Map.of("erro", exception.getBindingResult().getFieldErrors().stream()
                .findFirst().map(e -> e.getDefaultMessage()).orElse("Dados inválidos."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflito() { return Map.of("erro", "CPF já cadastrado."); }
}