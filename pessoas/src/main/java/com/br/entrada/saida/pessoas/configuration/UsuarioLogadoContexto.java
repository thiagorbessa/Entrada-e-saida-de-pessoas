package com.br.entrada.saida.pessoas.configuration;

import com.br.entrada.saida.pessoas.model.Usuario;
import com.br.entrada.saida.pessoas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component
@RequestScope
@RequiredArgsConstructor
public class UsuarioLogadoContexto {

    private final UsuarioRepository usuarioRepository;
    private boolean consultado;
    private Usuario usuarioAtual;

    public Usuario obterAtual() {
        if (!consultado) {
            consultado = true;
            Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
            if (autenticacao != null && autenticacao.isAuthenticated()
                    && autenticacao.getName() != null && !"anonymousUser".equals(autenticacao.getName())) {
                usuarioAtual = usuarioRepository.buscarPorCpfComUnidades(autenticacao.getName()).orElse(null);
            }
        }
        return usuarioAtual;
    }
}