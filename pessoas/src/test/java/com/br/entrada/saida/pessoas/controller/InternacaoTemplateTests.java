package com.br.entrada.saida.pessoas.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class InternacaoTemplateTests {

    private static final DefaultCsrfToken CSRF_TOKEN = new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "token");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void renderizaListagemComTodosOsRegistrosEHistorico() throws Exception {
        mockMvc.perform(get("/internacao").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(view().name("internacao/listar-internacao"));

        mockMvc.perform(get("/internacao").param("todos", "false").param("historico", "true")
                        .requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(view().name("internacao/listar-internacao"));
    }
}