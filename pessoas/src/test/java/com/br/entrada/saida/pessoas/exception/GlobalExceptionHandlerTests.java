package com.br.entrada.saida.pessoas.exception;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTests {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void cadaBloqueioDeInternacaoRedirecionaParaListagemComMensagem() {
        String mensagem = "Acesso bloqueado: O paciente já possui 1 acompanhante(s) ativo(s) no momento.";

        for (int tentativa = 0; tentativa < 2; tentativa++) {
            MockHttpServletRequest request = new MockHttpServletRequest(
                    "POST", "/internacao/acompanhante/entrada/123");
            RedirectAttributesModelMap atributos = new RedirectAttributesModelMap();

            String destino = handler.handleSistemaException(
                    new RegraNegocioException("Limite simultâneo atingido", mensagem),
                    atributos,
                    request,
                    new MockHttpServletResponse(),
                    new ExtendedModelMap());

            assertEquals("redirect:/internacao", destino);
            assertEquals(mensagem, atributos.getFlashAttributes().get("erro"));
        }
    }

    @Test
    void bloqueioPreservaFiltrosDaListagemDeInternacao() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/internacao/acompanhante/entrada/123");
        request.addHeader("Referer", "http://localhost:8080/internacao?todos=false&pacientePage=2");
        RedirectAttributesModelMap atributos = new RedirectAttributesModelMap();

        String destino = handler.handleSistemaException(
                new RegraNegocioException("Limite simultâneo atingido", "Acesso bloqueado."),
                atributos,
                request,
                new MockHttpServletResponse(),
                new ExtendedModelMap());

        assertEquals("redirect:/internacao?todos=false&pacientePage=2", destino);
    }
}