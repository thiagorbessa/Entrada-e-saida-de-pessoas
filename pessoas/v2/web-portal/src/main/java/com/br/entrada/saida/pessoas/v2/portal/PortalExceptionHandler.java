package com.br.entrada.saida.pessoas.v2.portal;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
@Slf4j
public class PortalExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ModelAndView acessoNegado(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String title = status.value() == HttpStatus.FORBIDDEN.value() ? "Acesso não autorizado" : "Solicitação inválida";
        return paginaErro(title, exception.getReason() == null ? "Não foi possível atender à solicitação." : exception.getReason(), status);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView regraNegocio(IllegalArgumentException exception) {
        return paginaErro("Dados inválidos", exception.getMessage(), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView erroInesperado(Exception exception) {
        log.error("Falha inesperada ao processar uma página da V2", exception);
        return paginaErro("Erro interno", "Não foi possível concluir a operação. Tente novamente mais tarde.", HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ModelAndView paginaErro(String title, String message, HttpStatusCode status) {
        ModelAndView result = new ModelAndView("error");
        result.setStatus(status);
        result.addObject("titulo", title);
        result.addObject("mensagem", message);
        return result;
    }
}