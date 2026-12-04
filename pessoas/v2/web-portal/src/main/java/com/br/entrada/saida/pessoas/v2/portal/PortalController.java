package com.br.entrada.saida.pessoas.v2.portal;

import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteDto;
import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.ActorContext;
import com.br.entrada.saida.pessoas.v2.contracts.AuditEvent;
import com.br.entrada.saida.pessoas.v2.contracts.LoginRequest;
import com.br.entrada.saida.pessoas.v2.contracts.LoginResult;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteDto;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaDto;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaRequest;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioDto;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioRequest;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@Slf4j
public class PortalController {
    private static final Set<String> PERFIS_ADMIN = Set.of("ROLE_GERAL", "ROLE_SISTEMA");
    private final PortalApiClient api;
    private final ObjectMapper objectMapper;

    @GetMapping("/")
    public String home(Model model, HttpServletRequest request) {
        preparar(model, request);
        try {
            model.addAttribute("bootstrapNecessario", api.bootstrapNecessario());
        } catch (RuntimeException exception) {
            model.addAttribute("erro", "Os serviços da V2 ainda não estão disponíveis.");
        }
        return "index";
    }

    @GetMapping("/setup")
    public String setup(Model model, HttpServletRequest request) {
        preparar(model, request);
        if (!api.bootstrapNecessario()) return "redirect:/";
        model.addAttribute("unidades", List.of("HC1", "HC2", "HC3", "HC4", "COAD", "MP", "CPQ", "DIPAT"));
        return "setup";
    }

    @PostMapping("/setup")
    public String configurarPrimeiroAdmin(@RequestParam String nomeCompleto, @RequestParam String cpf,
                                          @RequestParam String senha, RedirectAttributes redirect) {
        try {
            api.bootstrap(new BootstrapRequest(nomeCompleto, cpf, senha, Set.of("HC1", "HC2", "HC3", "HC4", "COAD", "MP", "CPQ", "DIPAT")));
            redirect.addFlashAttribute("sucesso", "Administrador criado. Entre com suas credenciais.");
            return "redirect:/";
        } catch (RuntimeException exception) {
            redirect.addFlashAttribute("erro", mensagem(exception));
            return "redirect:/setup";
        }
    }

    @PostMapping("/login")
    public String login(@RequestParam String cpf, @RequestParam String senha,
                        @RequestParam(required = false) String codigoMfa,
                        HttpServletRequest request, RedirectAttributes redirect) {
        try {
            LoginResult result = api.login(new LoginRequest(cpf, senha, codigoMfa));
            HttpSession session = request.getSession(true);
            request.changeSessionId();
            session.setAttribute("usuarioV2", result.usuario());
            return "redirect:/";
        } catch (RuntimeException exception) {
            redirect.addFlashAttribute("erro", mensagem(exception));
            return "redirect:/";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return "redirect:/";
    }

    @GetMapping("/pessoas")
    public String listarPessoas(@RequestParam(required = false) String termo, Model model,
                                HttpServletRequest request) {
        ActorContext usuarioLogado = usuarioLogado(request);
        List<PessoaDto> pessoas = api.pessoas(termo);
        if (!isAdmin(usuarioLogado)) pessoas = pessoas.stream().filter(p -> usuarioLogado.units().contains(p.unidade())).toList();
        preparar(model, request);
        model.addAttribute("pessoas", pessoas);
        model.addAttribute("termo", termo);
        return "pessoas/listar";
    }

    @GetMapping("/pessoas/nova")
    public String novaPessoa(Model model, HttpServletRequest request) {
        preparar(model, request);
        model.addAttribute("pessoa", null);
        model.addAttribute("unidades", unidadesPermitidas(usuarioLogado(request)));
        return "pessoas/formulario";
    }

    @GetMapping("/pessoas/{id}/editar")
    public String editarPessoa(@PathVariable UUID id, Model model, HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        PessoaDto pessoa = api.pessoas(null).stream().filter(p -> p.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada ou sem acesso à unidade."));
        validarUnidade(actor, pessoa.unidade());
        preparar(model, request);
        model.addAttribute("pessoa", pessoa);
        model.addAttribute("unidades", unidadesPermitidas(actor));
        return "pessoas/formulario";
    }

    @PostMapping("/pessoas/salvar")
    public String salvarPessoa(@RequestParam(required = false) UUID id, @RequestParam String nome,
                               @RequestParam String cpf, @RequestParam(required = false) String identidade,
                               @RequestParam(required = false) String telefone, @RequestParam String unidade,
                               @RequestParam String setor, @RequestParam String andar,
                               @RequestParam String paciente, @RequestParam(required = false) String observacao,
                               @RequestParam(required = false) MultipartFile foto, HttpServletRequest request,
                               RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            validarUnidade(actor, unidade);
            PessoaDto pessoa = api.salvarPessoa(id, new PessoaRequest(nome, cpf, identidade, telefone,
                    unidade, setor, andar, paciente, observacao), actor.userId(), actor.cpf(), actor.name());
            salvarFotoSeEnviada("PESSOA", pessoa.cpf(), foto);
            auditar(actor, id == null ? "CRIACAO" : "EDICAO", "PESSOA", pessoa.id(), pessoa.nome());
            redirect.addFlashAttribute("sucesso", "Cadastro de pessoa salvo.");
        } catch (RuntimeException | IOException exception) {
            redirect.addFlashAttribute("erro", mensagem(exception));
        }
        return "redirect:/pessoas";
    }

    @PostMapping("/pessoas/{id}/entrada")
    public String entradaPessoa(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            PessoaDto pessoa = api.pessoas(null).stream().filter(p -> p.id().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada."));
            validarUnidade(actor, pessoa.unidade());
            api.entradaPessoa(id, actor.userId(), actor.cpf(), actor.name());
            auditar(actor, "ENTRADA", "PESSOA", id, pessoa.nome());
            redirect.addFlashAttribute("sucesso", "Entrada registrada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/pessoas";
    }

    @PostMapping("/pessoas/registros/{id}/saida")
    public String saidaPessoa(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            PessoaDto pessoa = api.pessoas(null).stream().filter(p -> id.equals(p.movimentoId())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Movimento em andamento não encontrado."));
            validarUnidade(actor, pessoa.unidade());
            api.saidaPessoa(id, actor.userId(), actor.cpf(), actor.name());
            auditar(actor, "SAIDA", "PESSOA", pessoa.id(), pessoa.nome());
            redirect.addFlashAttribute("sucesso", "Saída registrada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/pessoas";
    }

    @PostMapping("/pessoas/{id}/excluir")
    public String excluirPessoa(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            exigirAdmin(actor);
            api.excluirPessoa(id);
            auditar(actor, "EXCLUSAO", "PESSOA", id, id.toString());
            redirect.addFlashAttribute("sucesso", "Pessoa excluída.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/pessoas";
    }

    @GetMapping("/pessoas/{id}/historico")
    public String historicoPessoa(@PathVariable UUID id, Model model, HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        PessoaDto pessoa = api.pessoas(null).stream().filter(p -> p.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada ou sem acesso à unidade."));
        validarUnidade(actor, pessoa.unidade());
        preparar(model, request);
        model.addAttribute("pessoa", pessoa);
        model.addAttribute("historico", api.historicoPessoa(id));
        return "pessoas/historico";
    }

    @GetMapping("/internacao")
    public String listarInternacao(@RequestParam(required = false) String termo, Model model,
                                   HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        List<PacienteDto> pacientes = api.pacientes(termo);
        List<AcompanhanteDto> acompanhantes = api.acompanhantes();
        if (!isAdmin(actor)) {
            pacientes = pacientes.stream().filter(p -> actor.units().contains(p.unidade())).toList();
            acompanhantes = acompanhantes.stream().filter(a -> actor.units().contains(a.unidade())).toList();
        }
        preparar(model, request);
        model.addAttribute("pacientes", pacientes);
        model.addAttribute("acompanhantes", acompanhantes);
        model.addAttribute("pacientesAtivos", pacientes.stream().filter(p -> p.horaSaida() == null).toList());
        model.addAttribute("termo", termo);
        model.addAttribute("pacienteEdit", null);
        model.addAttribute("acompanhanteEdit", null);
        model.addAttribute("unidades", unidadesPermitidas(actor));
        return "internacao/listar";
    }

    @PostMapping("/internacao/paciente/salvar")
    public String salvarPaciente(@RequestParam(required = false) UUID id, @RequestParam String nome,
                                 @RequestParam String cpf, @RequestParam(required = false) String telefone,
                                 @RequestParam String unidade, @RequestParam String andar,
                                 @RequestParam String leito, @RequestParam(required = false) String observacao,
                                 @RequestParam(required = false) Integer limiteSimultaneos,
                                 @RequestParam(required = false) Integer limiteTotal,
                                 @RequestParam(required = false) String autorizadoPor,
                                 @RequestParam(required = false) MultipartFile foto,
                                 HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            validarUnidade(actor, unidade);
            if (id != null) {
                PacienteDto existente = obterPaciente(id);
                validarUnidade(actor, existente.unidade());
            }
            if (!isAdmin(actor) && (limiteSimultaneos != null || limiteTotal != null || autorizadoPor != null)) {
                throw new IllegalArgumentException("Somente administradores podem alterar limites de acompanhantes.");
            }
            PacienteDto paciente = api.salvarPaciente(id, new PacienteRequest(nome, cpf, telefone, unidade, andar,
                    leito, observacao, limiteSimultaneos, limiteTotal, autorizadoPor), actor.userId());
            salvarFotoSeEnviada("PACIENTE", paciente.cpf(), foto);
            auditar(actor, id == null ? "INTERNACAO" : "EDICAO", "PACIENTE", paciente.id(), paciente.nome());
            redirect.addFlashAttribute("sucesso", "Paciente salvo.");
        } catch (RuntimeException | IOException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @GetMapping("/internacao/paciente/{id}/editar")
    public String editarPaciente(@PathVariable UUID id, Model model, HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        PacienteDto paciente = obterPaciente(id);
        validarUnidade(actor, paciente.unidade());
        preparar(model, request);
        model.addAttribute("pacienteEdit", paciente);
        model.addAttribute("acompanhanteEdit", null);
        List<PacienteDto> pacientes = api.pacientes(null).stream()
                .filter(p -> isAdmin(actor) || actor.units().contains(p.unidade())).toList();
        model.addAttribute("pacientes", pacientes);
        List<AcompanhanteDto> acompanhantes = api.acompanhantes().stream()
                .filter(a -> isAdmin(actor) || actor.units().contains(a.unidade())).toList();
        model.addAttribute("acompanhantes", acompanhantes);
        model.addAttribute("pacientesAtivos", pacientes.stream().filter(p -> p.horaSaida() == null).toList());
        model.addAttribute("unidades", unidadesPermitidas(actor));
        return "internacao/listar";
    }

    @PostMapping("/internacao/paciente/{id}/saida")
    public String saidaPaciente(@PathVariable UUID id, @RequestParam String status,
                                HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            PacienteDto paciente = api.pacientes(null).stream().filter(p -> p.id().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Paciente não encontrado."));
            validarUnidade(actor, paciente.unidade());
            api.saidaPaciente(id, status, actor.userId());
            auditar(actor, status, "PACIENTE", id, paciente.nome());
            redirect.addFlashAttribute("sucesso", "Saída do paciente registrada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @PostMapping("/internacao/acompanhante/salvar")
    public String salvarAcompanhante(@RequestParam(required = false) UUID id, @RequestParam String nome, @RequestParam String cpf,
                                     @RequestParam(required = false) String telefone, @RequestParam String unidade,
                                     @RequestParam String andar, @RequestParam String leito,
                                     @RequestParam UUID pacienteId, @RequestParam(required = false) MultipartFile foto,
                                     HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            validarUnidade(actor, unidade);
            PacienteDto paciente = obterPaciente(pacienteId);
            validarUnidade(actor, paciente.unidade());
            AcompanhanteDto acompanhante = api.salvarAcompanhante(id, new AcompanhanteRequest(nome, cpf, telefone,
                    unidade, andar, leito, pacienteId), actor.userId(), actor.cpf(), actor.name());
            salvarFotoSeEnviada("ACOMPANHANTE", acompanhante.cpf(), foto);
            auditar(actor, "CADASTRO", "ACOMPANHANTE", acompanhante.id(), acompanhante.nome());
            redirect.addFlashAttribute("sucesso", "Acompanhante cadastrado.");
        } catch (RuntimeException | IOException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @GetMapping("/internacao/acompanhante/{id}/editar")
    public String editarAcompanhante(@PathVariable UUID id, Model model, HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        AcompanhanteDto acompanhante = obterAcompanhante(id);
        validarUnidade(actor, acompanhante.unidade());
        preparar(model, request);
        model.addAttribute("acompanhanteEdit", acompanhante);
        model.addAttribute("pacienteEdit", null);
        List<PacienteDto> pacientes = api.pacientes(null).stream()
                .filter(p -> isAdmin(actor) || actor.units().contains(p.unidade())).toList();
        model.addAttribute("pacientes", pacientes);
        List<PacienteDto> ativos = new java.util.ArrayList<>(pacientes.stream().filter(p -> p.horaSaida() == null).toList());
        pacientes.stream().filter(p -> p.id().equals(acompanhante.pacienteId())).findFirst()
                .filter(p -> ativos.stream().noneMatch(a -> a.id().equals(p.id()))).ifPresent(ativos::add);
        model.addAttribute("pacientesAtivos", ativos);
        List<AcompanhanteDto> acompanhantes = api.acompanhantes().stream()
                .filter(a -> isAdmin(actor) || actor.units().contains(a.unidade())).toList();
        model.addAttribute("acompanhantes", acompanhantes);
        model.addAttribute("unidades", unidadesPermitidas(actor));
        return "internacao/listar";
    }

    @PostMapping("/internacao/acompanhante/{id}/entrada")
    public String entradaAcompanhante(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            AcompanhanteDto acompanhante = obterAcompanhante(id);
            validarUnidade(actor, acompanhante.unidade());
            api.entradaAcompanhante(id, actor.userId(), actor.cpf(), actor.name());
            auditar(actor, "ENTRADA", "ACOMPANHANTE", id, acompanhante.nome());
            redirect.addFlashAttribute("sucesso", "Entrada do acompanhante registrada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @PostMapping("/internacao/acompanhante/{id}/saida")
    public String saidaAcompanhante(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            AcompanhanteDto acompanhante = obterAcompanhante(id);
            validarUnidade(actor, acompanhante.unidade());
            api.saidaAcompanhante(id, actor.userId(), actor.cpf(), actor.name());
            auditar(actor, "SAIDA", "ACOMPANHANTE", id, acompanhante.nome());
            redirect.addFlashAttribute("sucesso", "Saída do acompanhante registrada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @PostMapping("/internacao/acompanhante/{id}/status")
    public String statusAcompanhante(@PathVariable UUID id, @RequestParam boolean ativo,
                                     HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            exigirAdmin(actor);
            AcompanhanteDto acompanhante = obterAcompanhante(id);
            validarUnidade(actor, acompanhante.unidade());
            api.statusAcompanhante(id, ativo);
            auditar(actor, ativo ? "ATIVACAO" : "INATIVACAO", "ACOMPANHANTE", id, acompanhante.nome());
            redirect.addFlashAttribute("sucesso", "Status do acompanhante atualizado.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/internacao";
    }

    @GetMapping("/auditoria")
    public String auditoria(Model model, HttpServletRequest request) {
        exigirAdmin(usuarioLogado(request));
        preparar(model, request);
        model.addAttribute("eventos", api.auditoria());
        return "auditoria/listar";
    }

    @GetMapping("/usuarios")
    public String usuarios(Model model, HttpServletRequest request) {
        exigirAdmin(usuarioLogado(request));
        preparar(model, request);
        model.addAttribute("usuarios", api.usuarios());
        model.addAttribute("unidades", List.of("HC1", "HC2", "HC3", "HC4", "COAD", "MP", "CPQ", "DIPAT"));
        return "usuarios/listar";
    }

    @PostMapping("/usuarios/salvar")
    public String salvarUsuario(@RequestParam String nomeCompleto, @RequestParam String cpf,
                                @RequestParam String senha, @RequestParam String perfil,
                                @RequestParam(required = false) List<String> unidades,
                                HttpServletRequest request, RedirectAttributes redirect) {
        ActorContext actor = usuarioLogado(request);
        try {
            exigirAdmin(actor);
            UsuarioDto usuario = api.criarUsuario(new UsuarioRequest(nomeCompleto, cpf, senha, perfil,
                    unidades == null ? Set.of() : Set.copyOf(unidades)));
            auditar(actor, "CRIACAO", "USUARIO", usuario.id(), usuario.nomeCompleto());
            redirect.addFlashAttribute("sucesso", "Usuário criado.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/usuarios";
    }

    @GetMapping("/2fa")
    public String configuracaoMfa(Model model, HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        preparar(model, request);
        List<UsuarioDto> users = api.usuarios();
        model.addAttribute("mfaAtivo", users.stream().filter(u -> u.id().equals(actor.userId())).findFirst().map(UsuarioDto::mfaAtivo).orElse(false));
        return "usuarios/mfa";
    }

    @PostMapping("/2fa/setup")
    public String iniciarMfa(HttpServletRequest request, RedirectAttributes redirect) {
        try {
            String secret = api.configurarMfa(usuarioLogado(request).userId());
            redirect.addFlashAttribute("mfaSecret", secret);
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/2fa";
    }

    @PostMapping("/2fa/confirmar")
    public String confirmarMfa(@RequestParam String codigo, HttpServletRequest request, RedirectAttributes redirect) {
        try {
            api.confirmarMfa(usuarioLogado(request).userId(), codigo);
            redirect.addFlashAttribute("sucesso", "Autenticação em duas etapas ativada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/2fa";
    }

    @PostMapping("/2fa/desativar")
    public String desativarMfa(@RequestParam String codigo, HttpServletRequest request, RedirectAttributes redirect) {
        try {
            api.desativarMfa(usuarioLogado(request).userId(), codigo);
            redirect.addFlashAttribute("sucesso", "Autenticação em duas etapas desativada.");
        } catch (RuntimeException exception) { redirect.addFlashAttribute("erro", mensagem(exception)); }
        return "redirect:/2fa";
    }

    @GetMapping("/fotos/{tipo}/{cpf}.jpeg")
    public org.springframework.http.ResponseEntity<byte[]> foto(@PathVariable String tipo, @PathVariable String cpf,
                                                                 HttpServletRequest request) {
        ActorContext actor = usuarioLogado(request);
        String cpfLimpo = cpf.replaceAll("\\D", "");
        String tipoNormalizado = tipo.toUpperCase(java.util.Locale.ROOT);
        boolean acessivel = isAdmin(actor) || actor != null && switch (tipoNormalizado) {
            case "PESSOA" -> api.pessoas(null).stream()
                    .anyMatch(p -> p.cpf().equals(cpfLimpo) && actor.units().contains(p.unidade()));
            case "PACIENTE" -> api.pacientes(null).stream()
                    .anyMatch(p -> p.cpf().equals(cpfLimpo) && actor.units().contains(p.unidade()));
            case "ACOMPANHANTE" -> api.acompanhantes().stream()
                    .anyMatch(a -> a.cpf().equals(cpfLimpo) && actor.units().contains(a.unidade()));
            default -> false;
        };
        if (!acessivel) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem acesso a esta foto.");
        return org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.IMAGE_JPEG)
                .header("Cache-Control", "no-store").body(api.foto(tipoNormalizado, cpf));
    }

    private void preparar(Model model, HttpServletRequest request) {
        model.addAttribute("csrfToken", request.getAttribute("csrfToken"));
        model.addAttribute("usuarioLogado", usuarioLogado(request));
    }

    private ActorContext usuarioLogado(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (ActorContext) session.getAttribute("usuarioV2");
    }

    private List<String> unidadesPermitidas(ActorContext actor) {
        return isAdmin(actor) ? List.of("HC1", "HC2", "HC3", "HC4", "COAD", "MP", "CPQ", "DIPAT")
                : actor.units().stream().sorted().toList();
    }

    private boolean isAdmin(ActorContext actor) { return actor != null && PERFIS_ADMIN.contains(actor.profile()); }

    private void exigirAdmin(ActorContext actor) {
        if (!isAdmin(actor)) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Ação permitida somente para administradores.");
    }

    private void validarUnidade(ActorContext actor, String unidade) {
        if (!isAdmin(actor) && (actor == null || !actor.units().contains(unidade))) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem acesso a esta unidade.");
        }
    }

    private PacienteDto obterPaciente(UUID id) {
        return api.pacientes(null).stream().filter(p -> p.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Paciente internado não encontrado."));
    }

    private AcompanhanteDto obterAcompanhante(UUID id) {
        return api.acompanhantes().stream().filter(a -> a.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Acompanhante não encontrado."));
    }

    private void salvarFotoSeEnviada(String tipo, String cpf, MultipartFile foto) throws IOException {
        if (foto != null && !foto.isEmpty()) api.salvarFoto(tipo, cpf, foto);
    }

    private void auditar(ActorContext actor, String action, String entity, UUID entityId, String description) {
        try {
            api.registrarAuditoria(new AuditEvent(UUID.randomUUID(), actor.userId(), actor.cpf(), actor.name(), action,
                    entity, entityId, description, null, Instant.now()));
        } catch (RuntimeException exception) {
            log.warn("Evento de auditoria não pôde ser enviado: ação={}, entidade={}, id={}", action, entity, entityId);
        }
    }

    private String mensagem(Throwable exception) {
        if (exception instanceof RestClientResponseException response) {
            try {
                var body = objectMapper.readValue(response.getResponseBodyAsString(), new TypeReference<java.util.Map<String, String>>() { });
                if (body.get("erro") != null) return body.get("erro");
            } catch (IOException ignored) { }
            if (response.getStatusCode().is4xxClientError()) return "A operação foi rejeitada. Verifique os dados informados.";
        }
        if (exception instanceof org.springframework.web.server.ResponseStatusException statusException) {
            return statusException.getReason() == null ? "Acesso negado." : statusException.getReason();
        }
        return "Não foi possível concluir a operação. Tente novamente.";
    }

    private record BootstrapRequest(String nomeCompleto, String cpf, String senha, Set<String> unidades) { }
}