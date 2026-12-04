package com.br.entrada.saida.pessoas.v2.contracts;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class InternalApiSecurityConfiguration {
    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> internalApiTokenFilter(
            @Value("${INTERNAL_API_TOKEN:local-dev-internal-token-change-before-sharing-2026}") String token) {
        OncePerRequestFilter filter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                            FilterChain filterChain) throws ServletException, IOException {
                String apiPrefix = request.getContextPath() + "/api/";
                if (request.getRequestURI().startsWith(apiPrefix)) {
                    String provided = request.getHeader("X-Internal-Token");
                    byte[] expectedBytes = token.getBytes(StandardCharsets.UTF_8);
                    byte[] providedBytes = provided == null ? new byte[0] : provided.getBytes(StandardCharsets.UTF_8);
                    if (token.isBlank() || !MessageDigest.isEqual(expectedBytes, providedBytes)) {
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Credencial interna inválida.");
                        return;
                    }
                }
                filterChain.doFilter(request, response);
            }
        };
        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}