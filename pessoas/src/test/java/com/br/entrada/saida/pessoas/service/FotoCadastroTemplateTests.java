package com.br.entrada.saida.pessoas.service;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class FotoCadastroTemplateTests {

    @Test
    void renderizaFragmentoDeCapturaDeFotoSemFotoExistente() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        String html = engine.process("teste-captura-foto", new Context(Locale.forLanguageTag("pt-BR")));

        assertThat(html).contains("id=\"fotoPessoa\"", "Usar webcam", "Capturar foto", "name=\"foto\"");
    }
}