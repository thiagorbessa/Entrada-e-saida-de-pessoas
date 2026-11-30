package com.br.entrada.saida.pessoas.controller;

import com.br.entrada.saida.pessoas.configuration.UsuarioLogadoContexto;
import com.br.entrada.saida.pessoas.model.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalControllerAdvice {

    @ModelAttribute
    public void adicionarAvisoMfa(Model model, HttpServletRequest request) {
        Usuario usuario = UsuarioLogadoContexto.obter(request);
        if (usuario != null && !usuario.isMfaAtivo()) {
            int acessos = usuario.getAcessosSemMfa() == null ? 0 : usuario.getAcessosSemMfa();
            int limite = usuario.getLimiteAcessosSemMfa() == null ? 3 : usuario.getLimiteAcessosSemMfa();

            if (acessos <= limite) {
                int restantes = limite - acessos + 1;
                String mensagem = restantes == 1
                        ? "ÚLTIMO AVISO: No seu próximo login, a Autenticação de 2 Fatores será obrigatória!"
                        : "Atenção: A Autenticação de 2 Fatores será obrigatória em " + restantes + " acesso(s).";
                model.addAttribute("alertaMfa", mensagem);
            }
        }
    }
}