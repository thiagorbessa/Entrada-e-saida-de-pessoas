package com.br.entrada.saida.pessoas.configuration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AcessoNegadoHandlerTests {

    private final AcessoNegadoHandler handler = new AcessoNegadoHandler();

    @AfterEach
    void limparContextoSeguranca() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void redirecionaBloqueioDeRegistroParaListagemMantendoFiltros() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/registros/entrada");
        request.addHeader("Referer", "http://localhost:8080/pessoas?page=2&size=30&termo=ana");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("Acesso negado"));

        assertEquals("/pessoas?page=2&size=30&termo=ana&bloqueio=1",
                response.getRedirectedUrl());
    }

    @Test
    void bloqueioDeRegistroSemRefererRetornaParaListagem() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/registros/entrada");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.handle(request, response, new AccessDeniedException("Acesso negado"));

        assertEquals("/pessoas?bloqueio=1", response.getRedirectedUrl());
    }
}