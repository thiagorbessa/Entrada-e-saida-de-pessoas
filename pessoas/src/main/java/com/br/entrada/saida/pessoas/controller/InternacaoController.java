package com.br.entrada.saida.pessoas.controller;

import com.br.entrada.saida.pessoas.dto.AcompanhanteRecord;
import com.br.entrada.saida.pessoas.dto.PacienteInternadoRecord;
import com.br.entrada.saida.pessoas.configuration.UsuarioLogadoContexto;
import com.br.entrada.saida.pessoas.model.Acompanhante;
import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.StatusInternacao;
import com.br.entrada.saida.pessoas.model.Unidade;
import com.br.entrada.saida.pessoas.model.Usuario;
import com.br.entrada.saida.pessoas.repository.AcompanhanteRepository;
import com.br.entrada.saida.pessoas.repository.PacienteInternadoRepository;
import com.br.entrada.saida.pessoas.service.InternacaoService;
import com.br.entrada.saida.pessoas.exception.RecursoNaoEncontradoException;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/internacao")
@RequiredArgsConstructor
public class InternacaoController {

    private static final Set<String> CAMPOS_ORDENACAO_PACIENTES = Set.of(
            "cpf", "nome", "telefone", "unidade", "andar", "leito", "horaEntrada", "horaSaida", "status", "observacao");
    private static final Set<String> CAMPOS_ORDENACAO_ACOMPANHANTES = Set.of(
            "cpf", "nome", "telefone", "paciente.nome", "unidade", "andar", "leito", "horaEntrada", "horaSaida");

    private final InternacaoService internacaoService;
    private final PacienteInternadoRepository pacienteRepository;
    private final AcompanhanteRepository acompanhanteRepository;
    private final UsuarioLogadoContexto usuarioLogadoContexto;

    private Usuario obterUsuarioLogado(Principal principal) {
        if (principal == null) return null;
        return usuarioLogadoContexto.obterAtual();
    }

    private List<Unidade> obterUnidadesPermitidas(Usuario usuarioLogado) {
        if (internacaoService.isAdmin(usuarioLogado)) {
            return List.of(Unidade.values());
        }
        if (usuarioLogado != null && usuarioLogado.getUnidades() != null && !usuarioLogado.getUnidades().isEmpty()) {
            return usuarioLogado.getUnidades().stream().collect(Collectors.toList());
        }
        return List.of();
    }

    @GetMapping
    public String listar(@RequestParam(value = "termo", required = false) String termo,
                         @RequestParam(value = "todos", defaultValue = "true") boolean todos,
                         @RequestParam(value = "historico", defaultValue = "false") boolean historico,
                         @RequestParam(value = "pacientePage", defaultValue = "0") int pacientePage,
                         @RequestParam(value = "pacienteSize", defaultValue = "10") int pacienteSize,
                         @RequestParam(value = "pacienteSort", defaultValue = "horaEntrada") String pacienteSort,
                         @RequestParam(value = "pacienteDirection", defaultValue = "desc") String pacienteDirection,
                         @RequestParam(value = "acompanhantePage", defaultValue = "0") int acompanhantePage,
                         @RequestParam(value = "acompanhanteSize", defaultValue = "10") int acompanhanteSize,
                         @RequestParam(value = "acompanhanteSort", defaultValue = "horaEntrada") String acompanhanteSort,
                         @RequestParam(value = "acompanhanteDirection", defaultValue = "desc") String acompanhanteDirection,
                         Model model, Principal principal) {
        Usuario usuarioLogado = obterUsuarioLogado(principal);

        String termoNormalizado = termo == null || termo.isBlank() ? null : termo.trim();
        Pageable pageablePacientes = criarPageable(pacientePage, pacienteSize, pacienteSort, pacienteDirection,
                CAMPOS_ORDENACAO_PACIENTES, "horaEntrada");
        Pageable pageableAcompanhantes = criarPageable(acompanhantePage, acompanhanteSize, acompanhanteSort, acompanhanteDirection,
                CAMPOS_ORDENACAO_ACOMPANHANTES, "horaEntrada");
        Page<PacienteInternado> paginaPacientes = internacaoService.listarPacientesPaginado(usuarioLogado, termoNormalizado, todos, historico, pageablePacientes);
        Page<Acompanhante> paginaAcompanhantes = internacaoService.listarAcompanhantesPaginado(usuarioLogado, termoNormalizado, todos, historico, pageableAcompanhantes);
        if (paginaPacientes.getContent().isEmpty() && paginaPacientes.getTotalElements() > 0) {
            pageablePacientes = PageRequest.of(paginaPacientes.getTotalPages() - 1,
                    pageablePacientes.getPageSize(), pageablePacientes.getSort());
            paginaPacientes = internacaoService.listarPacientesPaginado(usuarioLogado, termoNormalizado, todos, historico, pageablePacientes);
        }
        if (paginaAcompanhantes.getContent().isEmpty() && paginaAcompanhantes.getTotalElements() > 0) {
            pageableAcompanhantes = PageRequest.of(paginaAcompanhantes.getTotalPages() - 1,
                    pageableAcompanhantes.getPageSize(), pageableAcompanhantes.getSort());
            paginaAcompanhantes = internacaoService.listarAcompanhantesPaginado(usuarioLogado, termoNormalizado, todos, historico, pageableAcompanhantes);
        }
        List<PacienteInternado> pacientesAtivos = internacaoService.listarPacientesAtivosPorUsuario(usuarioLogado);

        model.addAttribute("usuarioLogado", usuarioLogado);
        model.addAttribute("pacientes", paginaPacientes.getContent());
        model.addAttribute("acompanhantes", paginaAcompanhantes.getContent());
        model.addAttribute("pacientesAtivos", pacientesAtivos);
        model.addAttribute("paginaPacientes", paginaPacientes);
        model.addAttribute("paginaAcompanhantes", paginaAcompanhantes);
        model.addAttribute("pacientesInicio", calcularInicio(paginaPacientes));
        model.addAttribute("pacientesFim", calcularFim(paginaPacientes));
        model.addAttribute("acompanhantesInicio", calcularInicio(paginaAcompanhantes));
        model.addAttribute("acompanhantesFim", calcularFim(paginaAcompanhantes));
        model.addAttribute("termo", termoNormalizado);
        model.addAttribute("todos", todos);
        model.addAttribute("historico", historico);
        model.addAttribute("pacienteSort", pageablePacientes.getSort().stream().findFirst().map(Sort.Order::getProperty).orElse("horaEntrada"));
        model.addAttribute("pacienteDirection", pageablePacientes.getSort().stream().findFirst().map(order -> order.getDirection().name().toLowerCase()).orElse("desc"));
        model.addAttribute("acompanhanteSort", pageableAcompanhantes.getSort().stream().findFirst().map(Sort.Order::getProperty).orElse("horaEntrada"));
        model.addAttribute("acompanhanteDirection", pageableAcompanhantes.getSort().stream().findFirst().map(order -> order.getDirection().name().toLowerCase()).orElse("desc"));
        model.addAttribute("pacientePage", paginaPacientes.getNumber());
        model.addAttribute("pacienteSize", paginaPacientes.getSize());
        model.addAttribute("acompanhantePage", paginaAcompanhantes.getNumber());
        model.addAttribute("acompanhanteSize", paginaAcompanhantes.getSize());
        model.addAttribute("unidades", obterUnidadesPermitidas(usuarioLogado));
        model.addAttribute("podeAlterarLimite", internacaoService.podeAlterarLimiteAcompanhantes(usuarioLogado));

        return "internacao/listar-internacao";
    }

    private Pageable criarPageable(int pagina, int tamanho, String ordenacao, String direcao,
                                   Set<String> camposPermitidos, String ordenacaoPadrao) {
        int tamanhoSeguro = Set.of(5, 10, 25, 50, 100).contains(tamanho) ? tamanho : 10;
        String campoSeguro = camposPermitidos.contains(ordenacao) ? ordenacao : ordenacaoPadrao;
        Sort.Direction direcaoSegura = "asc".equalsIgnoreCase(direcao) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(Math.max(0, pagina), tamanhoSeguro, Sort.by(direcaoSegura, campoSeguro));
    }

    private int calcularInicio(Page<?> pagina) {
        return pagina.getTotalElements() == 0 ? 0 : pagina.getNumber() * pagina.getSize() + 1;
    }

    private long calcularFim(Page<?> pagina) {
        return Math.min((long) (pagina.getNumber() + 1) * pagina.getSize(), pagina.getTotalElements());
    }

    @GetMapping("/paciente/novo")
    public String novoPaciente(Model model, Principal principal) {
        Usuario usuarioLogado = obterUsuarioLogado(principal);
        model.addAttribute("usuarioLogado", usuarioLogado);
        model.addAttribute("unidades", obterUnidadesPermitidas(usuarioLogado));
        return "internacao/formulario-paciente";
    }

    @GetMapping("/acompanhante/novo")
    public String novoAcompanhante(Model model, Principal principal) {
        Usuario usuarioLogado = obterUsuarioLogado(principal);
        model.addAttribute("usuarioLogado", usuarioLogado);
        model.addAttribute("unidades", obterUnidadesPermitidas(usuarioLogado));
        model.addAttribute("pacientesAtivos", internacaoService.listarPacientesAtivosPorUsuario(usuarioLogado));
        return "internacao/formulario-acompanhante";
    }

    private String redirecionarParaListagem(HttpServletRequest request) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath("/internacao");
        for (String parametro : List.of("termo", "todos", "historico", "pacientePage", "pacienteSize", "pacienteSort", "pacienteDirection",
                "acompanhantePage", "acompanhanteSize", "acompanhanteSort", "acompanhanteDirection")) {
            String valor = request.getParameter(parametro);
            if (valor != null && !valor.isBlank()) {
                url.queryParam(parametro, valor);
            }
        }
        return "redirect:" + url.build().encode().toUriString();
    }

    @PostMapping({"/paciente", "/paciente/salvar"})
    public String salvarPaciente(@Valid @ModelAttribute PacienteInternadoRecord dto,
                                 BindingResult result,
                                 @RequestParam(value = "foto", required = false) MultipartFile foto,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes,
                                 HttpServletRequest request) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("erro", result.getAllErrors().get(0).getDefaultMessage());
            return redirecionarParaListagem(request);
        }

        internacaoService.registrarEntradaPaciente(dto, obterUsuarioLogado(principal), foto);
        redirectAttributes.addFlashAttribute("sucesso", "Entrada do paciente internado registrada com sucesso!");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/paciente/entrada/{id}")
    public String registrarNovaEntradaPaciente(@PathVariable UUID id,
                                               Principal principal,
                                               RedirectAttributes redirectAttributes,
                                               HttpServletRequest request) {
        internacaoService.registrarNovaEntradaPaciente(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Nova entrada do paciente registrada com sucesso!");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/paciente/saida/{id}")
    public String registrarSaidaPaciente(@PathVariable UUID id,
                                         @RequestParam("statusSaida") StatusInternacao statusSaida,
                                         Principal principal,
                                         RedirectAttributes redirectAttributes,
                                         HttpServletRequest request) {
        internacaoService.registrarSaidaPaciente(id, statusSaida, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso",
                "Saída do paciente registrada como " + statusSaida.getDescricao() + ".");
        return redirecionarParaListagem(request);
    }

    @PostMapping({"/acompanhante", "/acompanhante/salvar"})
    public String salvarAcompanhante(@Valid @ModelAttribute AcompanhanteRecord dto,
                                     BindingResult result,
                                     @RequestParam(value = "foto", required = false) MultipartFile foto,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("erro", result.getAllErrors().get(0).getDefaultMessage());
            return redirecionarParaListagem(request);
        }

        internacaoService.registrarEntradaAcompanhante(dto, obterUsuarioLogado(principal), foto);
        redirectAttributes.addFlashAttribute("sucesso", "Entrada de acompanhante autorizada!");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/acompanhante/saida/{id}")
    public String registrarSaidaAcompanhante(@PathVariable UUID id,
                                             Principal principal,
                                             RedirectAttributes redirectAttributes,
                                             HttpServletRequest request) {
        internacaoService.registrarSaidaAcompanhante(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Saída do acompanhante registrada com sucesso.");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/acompanhante/entrada/{id}")
    public String registrarNovaEntradaAcompanhante(@PathVariable UUID id,
                                                   Principal principal,
                                                   RedirectAttributes redirectAttributes,
                                                   HttpServletRequest request) {
        internacaoService.registrarNovaEntradaAcompanhante(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Nova entrada do acompanhante autorizada!");
        return redirecionarParaListagem(request);
    }

    @GetMapping("/paciente/{id}/historico")
    public String historicoPaciente(@PathVariable UUID id, Model model, Principal principal, RedirectAttributes redirectAttributes) {
        Usuario usuarioLogado = obterUsuarioLogado(principal);
        PacienteInternado paciente = pacienteRepository.buscarComUsuariosPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        internacaoService.validarPermissaoUnidade(usuarioLogado, paciente.getUnidade());

        model.addAttribute("usuarioLogado", usuarioLogado);
        model.addAttribute("tipo", "PACIENTE");
        model.addAttribute("pessoa", paciente);
        model.addAttribute("pacienteVinculado", paciente.getNome());
        model.addAttribute("operadorCadastro",
                paciente.getUsuarioSaida() != null ? paciente.getUsuarioSaida().getNomeCompleto()
                        : (paciente.getUsuarioEntrada() != null ? paciente.getUsuarioEntrada().getNomeCompleto() : "-"));
        model.addAttribute("logs", internacaoService.buscarLogsPaciente(id));

        return "internacao/historico-internacao";
    }

    @GetMapping("/acompanhante/{id}/historico")
    public String historicoAcompanhante(@PathVariable UUID id, Model model, Principal principal, RedirectAttributes redirectAttributes) {
        Usuario usuarioLogado = obterUsuarioLogado(principal);
        Acompanhante acompanhante = acompanhanteRepository.buscarComRelacoesPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        internacaoService.validarPermissaoUnidade(usuarioLogado, acompanhante.getUnidade());

        model.addAttribute("usuarioLogado", usuarioLogado);
        model.addAttribute("tipo", "ACOMPANHANTE");
        model.addAttribute("pessoa", acompanhante);
        model.addAttribute("pacienteVinculado",
                acompanhante.getPaciente() != null ? acompanhante.getPaciente().getNome() : "-");
        model.addAttribute("operadorCadastro",
                acompanhante.getUsuarioSaida() != null ? acompanhante.getUsuarioSaida().getNomeCompleto()
                        : (acompanhante.getUsuarioEntrada() != null ? acompanhante.getUsuarioEntrada().getNomeCompleto() : "-"));
        model.addAttribute("logs", internacaoService.buscarLogsAcompanhante(id));

        return "internacao/historico-internacao";
    }

    @PostMapping("/paciente/editar/{id}")
    public String editarPaciente(@PathVariable UUID id,
                                 @Valid @ModelAttribute PacienteInternadoRecord dto,
                                 BindingResult result,
                                 @RequestParam(value = "foto", required = false) MultipartFile foto,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes,
                                 HttpServletRequest request) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("erro", result.getAllErrors().get(0).getDefaultMessage());
            return redirecionarParaListagem(request);
        }
        internacaoService.editarPaciente(id, dto, obterUsuarioLogado(principal), foto);
        redirectAttributes.addFlashAttribute("sucesso", "Dados do paciente atualizados com sucesso!");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/paciente/deletar/{id}")
    public String excluirPaciente(@PathVariable UUID id,
                                  Principal principal,
                                  RedirectAttributes redirectAttributes,
                                  HttpServletRequest request) {
        internacaoService.excluirPaciente(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Registro de paciente excluído com sucesso.");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/acompanhante/editar/{id}")
    public String editarAcompanhante(@PathVariable UUID id,
                                     @Valid @ModelAttribute AcompanhanteRecord dto,
                                     BindingResult result,
                                     @RequestParam(value = "foto", required = false) MultipartFile foto,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("erro", result.getAllErrors().get(0).getDefaultMessage());
            return redirecionarParaListagem(request);
        }
        internacaoService.editarAcompanhante(id, dto, obterUsuarioLogado(principal), foto);
        redirectAttributes.addFlashAttribute("sucesso", "Dados do acompanhante atualizados com sucesso!");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/acompanhante/deletar/{id}")
    public String excluirAcompanhante(@PathVariable UUID id,
                                      Principal principal,
                                      RedirectAttributes redirectAttributes,
                                      HttpServletRequest request) {
        internacaoService.excluirAcompanhante(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Registro de acompanhante excluído com sucesso.");
        return redirecionarParaListagem(request);
    }

    @PostMapping("/acompanhante/alternar-status/{id}")
    public String alternarStatusAcompanhante(@PathVariable UUID id,
                                             Principal principal,
                                             RedirectAttributes redirectAttributes,
                                             HttpServletRequest request) {
        internacaoService.alternarStatusAcompanhante(id, obterUsuarioLogado(principal));
        redirectAttributes.addFlashAttribute("sucesso", "Status do acompanhante alterado com sucesso.");
        return redirecionarParaListagem(request);
    }
}