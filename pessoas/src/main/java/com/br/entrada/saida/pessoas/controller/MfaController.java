package com.br.entrada.saida.pessoas.controller;

import com.br.entrada.saida.pessoas.exception.AcessoNegadoException;
import com.br.entrada.saida.pessoas.exception.RecursoNaoEncontradoException;
import com.br.entrada.saida.pessoas.model.Usuario;
import com.br.entrada.saida.pessoas.configuration.UsuarioLogadoContexto;
import com.br.entrada.saida.pessoas.repository.UsuarioRepository;
import com.br.entrada.saida.pessoas.service.AuditoriaService;
import com.br.entrada.saida.pessoas.service.MfaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
public class MfaController {

    private static final String SESSION_TEMP_SECRET = "MFA_TEMP_SECRET";

    private final UsuarioRepository usuarioRepository;
    private final MfaService mfaService;
    private final AuditoriaService auditoriaService;
    private final UsuarioLogadoContexto usuarioLogadoContexto;

    private Usuario getUsuarioLogado(Authentication auth) {
        return auth == null ? null : usuarioLogadoContexto.obterAtual();
    }

    // ==================== 1. ETAPA DE LOGIN (/login-2fa) ====================

    @GetMapping("/login-2fa")
    public String paginaLogin2fa() {
        return "login-2fa";
    }

    @PostMapping("/login-2fa")
    public String verificarLogin2fa(@RequestParam("codigo") String codigo,
                                    Authentication auth,
                                    HttpServletRequest request,
                                    RedirectAttributes redirectAttributes) {
        Usuario usuario = getUsuarioLogado(auth);
        if (usuario == null || !usuario.isMfaAtivo()) {
            return "redirect:/";
        }

        if (!mfaService.validarCodigo(usuario.getSecret2fa(), codigo)) {
            redirectAttributes.addFlashAttribute("erro", "Código inválido ou expirado. Tente novamente.");
            return "redirect:/login-2fa";
        }

        // Promove a sessão de ROLE_PRE_AUTH_2FA para o perfil real do usuário (ex: ROLE_GERAL)
        Authentication authCompleta = new UsernamePasswordAuthenticationToken(
                auth.getPrincipal(),
                auth.getCredentials(),
                List.of(new SimpleGrantedAuthority(usuario.getPerfil()))
        );
        SecurityContextHolder.getContext().setAuthentication(authCompleta);
        request.getSession().setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                SecurityContextHolder.getContext()
        );

        return "redirect:/pessoas";
    }

    // ==================== 2. CONFIGURAÇÃO DO PRÓPRIO USUÁRIO ====================

    @GetMapping("/2fa/configurar")
    public String configurar2fa(Model model, Authentication auth, HttpSession session) {
        Usuario usuario = getUsuarioLogado(auth);
        if (usuario == null) {
            return "redirect:/";
        }

        model.addAttribute("usuarioLogado", usuario);
        model.addAttribute("mfaAtivo", usuario.isMfaAtivo());

        if (!usuario.isMfaAtivo()) {
            String tempSecret = (String) session.getAttribute(SESSION_TEMP_SECRET);
            if (tempSecret == null) {
                tempSecret = mfaService.gerarNovaChaveSecreta();
                session.setAttribute(SESSION_TEMP_SECRET, tempSecret);
            }
            String qrCodeUri = mfaService.gerarQrCodeDataUri(tempSecret, usuario.getCpf());
            model.addAttribute("qrCodeUri", qrCodeUri);
            model.addAttribute("secretManual", tempSecret);
        }

        return "usuarios/configurar-2fa";
    }

    @PostMapping("/2fa/ativar")
    public String ativar2fa(@RequestParam("codigo") String codigo,
                            Authentication auth,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        Usuario usuario = getUsuarioLogado(auth);
        String tempSecret = (String) session.getAttribute(SESSION_TEMP_SECRET);

        if (usuario == null || tempSecret == null) {
            return "redirect:/2fa/configurar";
        }

        if (!mfaService.validarCodigo(tempSecret, codigo)) {
            redirectAttributes.addFlashAttribute("erro",
                    "Código incorreto. Escaneie o QR Code novamente e digite os 6 dígitos exibidos no aplicativo.");
            return "redirect:/2fa/configurar";
        }

        usuario.setSecret2fa(tempSecret);
        usuario.setMfaAtivo(true);
        usuario.setAcessosSemMfa(0);
        usuarioRepository.save(usuario);

        auditoriaService.registrar(usuario, "ATIVACAO_2FA", "USUARIO", usuario.getId(),
                usuario.getNomeCompleto(), "Ativou a autenticação em duas etapas (Google Authenticator)");

        redirectAttributes.addFlashAttribute("sucesso", "Verificação em duas etapas ativada com sucesso!");
        return "redirect:/2fa/configurar";
    }

    @PostMapping("/2fa/desativar")
    public String desativar2fa(@RequestParam("codigo") String codigo,
                               Authentication auth,
                               RedirectAttributes redirectAttributes) {
        Usuario usuario = getUsuarioLogado(auth);
        if (usuario == null || !usuario.isMfaAtivo()) {
            return "redirect:/2fa/configurar";
        }

        if (!mfaService.validarCodigo(usuario.getSecret2fa(), codigo)) {
            redirectAttributes.addFlashAttribute("erro",
                    "Código inválido. Informe o código atual do aplicativo para desativar o 2FA.");
            return "redirect:/2fa/configurar";
        }

        usuario.setSecret2fa(null);
        usuario.setMfaAtivo(false);
        usuarioRepository.save(usuario);

        auditoriaService.registrar(usuario, "DESATIVACAO_2FA", "USUARIO", usuario.getId(),
                usuario.getNomeCompleto(), "Desativou a autenticação em duas etapas");

        redirectAttributes.addFlashAttribute("sucesso", "Verificação em duas etapas desativada.");
        return "redirect:/2fa/configurar";
    }

    // ==================== 3. CONTROLE DE 2FA E ACESSOS PELO ADMIN GERAL ====================

    @PostMapping("/2fa/resetar/{id}")
    public String resetar2faAdmin(@PathVariable UUID id,
                                  Authentication auth,
                                  RedirectAttributes redirectAttributes) {
        Usuario admin = getUsuarioLogado(auth);
        if (admin == null || !"ROLE_GERAL".equals(admin.getPerfil())) {
            throw new AcessoNegadoException("Apenas o Administrador Geral pode resetar o 2FA de outros usuários.");
        }

        Usuario alvo = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        alvo.setSecret2fa(null);
        alvo.setMfaAtivo(false);
        alvo.setAcessosSemMfa(0);
        usuarioRepository.save(alvo);

        auditoriaService.registrar(admin, "RESET_2FA", "USUARIO", alvo.getId(),
                alvo.getNomeCompleto(), "Resetou a autenticação em duas etapas e zerou a contagem de acessos");

        redirectAttributes.addFlashAttribute("sucesso",
                "Autenticação 2FA resetada e contagem zerada para " + alvo.getNomeCompleto() + ".");
        return "redirect:/usuarios/" + id + "/editar";
    }

    @PostMapping("/2fa/gerenciar-acessos/{id}")
    public String gerenciarAcessosSemMfa(@PathVariable UUID id,
                                         @RequestParam("acao") String acao,
                                         @RequestParam(value = "novoLimite", required = false) Integer novoLimite,
                                         Authentication auth,
                                         RedirectAttributes redirectAttributes) {
        Usuario admin = getUsuarioLogado(auth);
        if (admin == null || !"ROLE_GERAL".equals(admin.getPerfil())) {
            throw new AcessoNegadoException("Apenas o Administrador Geral pode alterar os limites de acesso 2FA.");
        }

        Usuario alvo = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        if ("zerar".equals(acao)) {
            alvo.setAcessosSemMfa(0);
            usuarioRepository.save(alvo);

            auditoriaService.registrar(admin, "RESET_CONTAGEM_2FA", "USUARIO", alvo.getId(),
                    alvo.getNomeCompleto(), "Zerou a contagem de acessos sem 2FA");

            redirectAttributes.addFlashAttribute("sucesso",
                    "Contagem de acessos sem 2FA zerada para " + alvo.getNomeCompleto() + ".");
        } else if ("alterarLimite".equals(acao) && novoLimite != null && novoLimite >= 0) {
            alvo.setLimiteAcessosSemMfa(novoLimite);
            usuarioRepository.save(alvo);

            auditoriaService.registrar(admin, "ALTERACAO_LIMITE_2FA", "USUARIO", alvo.getId(),
                    alvo.getNomeCompleto(), "Alterou o limite de acessos sem 2FA para " + novoLimite);

            redirectAttributes.addFlashAttribute("sucesso",
                    "Limite de acessos sem 2FA atualizado para " + novoLimite + " acesso(s).");
        }

        return "redirect:/usuarios/" + id + "/editar";
    }
}