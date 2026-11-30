package com.br.entrada.saida.pessoas.configuration;

import com.br.entrada.saida.pessoas.model.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class UsuarioLogadoContexto {

    public static final String ATRIBUTO_USUARIO = "usuarioLogadoAtual";

    private UsuarioLogadoContexto() {
    }

    public static Usuario obterAtual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            return obter(atributos.getRequest());
        }
        return null;
    }

    public static Usuario obter(HttpServletRequest request) {
        Object usuario = request.getAttribute(ATRIBUTO_USUARIO);
        return usuario instanceof Usuario usuarioLogado ? usuarioLogado : null;
    }
}