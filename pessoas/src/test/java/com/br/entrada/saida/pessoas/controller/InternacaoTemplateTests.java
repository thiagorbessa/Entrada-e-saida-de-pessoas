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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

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

    @Test
    void cadastrosDePacienteEAcompanhanteAbremEmPaginasProprias() throws Exception {
        mockMvc.perform(get("/internacao/paciente/novo").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(view().name("internacao/formulario-paciente"));

        mockMvc.perform(get("/internacao/acompanhante/novo").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(view().name("internacao/formulario-acompanhante"));

        mockMvc.perform(get("/internacao").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/internacao/paciente/novo\"")))
                .andExpect(content().string(containsString("href=\"/internacao/acompanhante/novo\"")))
                .andExpect(content().string(not(containsString("id=\"modalNovoPaciente\""))))
                .andExpect(content().string(not(containsString("id=\"modalNovoAcompanhante\""))));
    }

    @Test
    void cadastroDeUsuarioContinuaEmPaginaPropriaComBotaoNaListagem() throws Exception {
        mockMvc.perform(get("/usuarios").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/usuarios/novo\"")))
                .andExpect(content().string(not(containsString("id=\"usuarioForm\""))));

        mockMvc.perform(get("/usuarios/novo").requestAttr("_csrf", CSRF_TOKEN))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/formulario"));
    }
}