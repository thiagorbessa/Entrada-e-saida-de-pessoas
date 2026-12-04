package com.br.entrada.saida.pessoas.configuration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;

@Component
public class AcessoNegadoHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        boolean anonimo = autenticacao == null || !autenticacao.isAuthenticated()
                || autenticacao instanceof AnonymousAuthenticationToken;
        boolean sessaoExpirada = anonimo && "POST".equalsIgnoreCase(request.getMethod())
                && request.getRequestedSessionId() != null && !request.isRequestedSessionIdValid();

        if (sessaoExpirada) {
            response.sendRedirect(request.getContextPath() + "/?sessaoExpirada=true");
            return;
        }

        String destino = resolverDestino(request);
        String separador = destino.contains("?") ? "&" : "?";
        response.sendRedirect(request.getContextPath() + destino + separador + "bloqueio=1");
    }

    private String resolverDestino(HttpServletRequest request) {
        String contexto = request.getContextPath();
        String uriAtual = request.getRequestURI();
        if (uriAtual == null || !uriAtual.startsWith(contexto + "/registros/")) {
            return "/";
        }

        String fallback = "/pessoas";
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return fallback;
        }

        try {
            URI uri = URI.create(referer);
            String caminho = uri.getPath();
            String prefixoPessoas = contexto + "/pessoas";
            if (caminho == null || !caminho.startsWith(prefixoPessoas)
                    || caminho.startsWith("//")
                    || (caminho.length() > prefixoPessoas.length()
                    && caminho.charAt(prefixoPessoas.length()) != '/')) {
                return fallback;
            }
            return caminho.substring(contexto.length())
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}