package com.br.entrada.saida.pessoas.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.sql.SQLException;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    private boolean isRequisicaoGet(HttpServletRequest request) {
        return "GET".equalsIgnoreCase(request.getMethod());
    }

    private boolean isRequisicaoParcial(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String requestedWith = request.getHeader("X-Requested-With");
        return "XMLHttpRequest".equalsIgnoreCase(requestedWith) || (uri != null && uri.endsWith("/buscar"));
    }

    private String resolverDestinoRedirect(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        String currentUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String prefixoInternacao = contextPath + "/internacao";
        boolean erroInternacao = currentUri != null && currentUri.startsWith(prefixoInternacao + "/");
        String destinoFallback = erroInternacao ? prefixoInternacao : contextPath + "/pessoas";

        if (referer != null && !referer.isBlank()) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getPath();
                if (erroInternacao) {
                    if (prefixoInternacao.equals(path)) {
                        return "redirect:" + path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
                    }
                    return "redirect:" + destinoFallback;
                }
                if (path != null && !path.isBlank() && !path.equals(currentUri)) {
                    String query = uri.getQuery();
                    return "redirect:" + path + (query != null ? "?" + query : "");
                }
            } catch (IllegalArgumentException ignored) {
                // Referer malformado: usa fallback seguro
            }
        }
        return "redirect:" + destinoFallback;
    }

    private String responderErro(HttpStatus status,
                                 String titulo,
                                 String mensagemUsuario,
                                 RedirectAttributes redirectAttributes,
                                 HttpServletRequest request,
                                 HttpServletResponse response,
                                 Model model) {
        response.setStatus(status.value());

        if (isRequisicaoParcial(request)) {
            model.addAttribute("erro", mensagemUsuario);
            return "error :: mensagemParcial";
        }

        // Em requisições GET, renderizar a página de erro evita loops de redirecionamento
        if (isRequisicaoGet(request)) {
            model.addAttribute("status", status.value());
            model.addAttribute("titulo", titulo);
            model.addAttribute("mensagem", mensagemUsuario);
            return "error";
        }

        redirectAttributes.addFlashAttribute("erro", mensagemUsuario);
        return resolverDestinoRedirect(request);
    }

    @ExceptionHandler(SistemaException.class)
    public String handleSistemaException(SistemaException ex,
                                         RedirectAttributes redirectAttributes,
                                         HttpServletRequest request,
                                         HttpServletResponse response,
                                         Model model) {
        log.warn("Regra de negócio/domínio [{}]: {}", ex.getTitulo(), ex.getMessage());
        return responderErro(ex.getStatus(), ex.getTitulo(), ex.getMessage(),
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler({AccessDeniedException.class, SecurityException.class})
    public String handleAccessDenied(Exception ex,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request,
                                     HttpServletResponse response,
                                     Model model) {
        log.warn("Tentativa de acesso não autorizado em {}: {}", request.getRequestURI(), ex.getMessage());
        String msg = (ex instanceof SecurityException && ex.getMessage() != null)
                ? ex.getMessage()
                : "Você não tem permissão para realizar esta operação.";
        return responderErro(HttpStatus.FORBIDDEN, "Acesso negado", msg,
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public String handleValidationExceptions(MethodArgumentNotValidException ex,
                                             RedirectAttributes redirectAttributes,
                                             HttpServletRequest request,
                                             HttpServletResponse response,
                                             Model model) {
        String mensagemErro = ex.getBindingResult().getAllErrors().isEmpty()
                ? "Dados inválidos enviados no formulário."
                : ex.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        return responderErro(HttpStatus.BAD_REQUEST, "Dados inválidos", mensagemErro,
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, PropertyReferenceException.class})
    public String handleBadRequest(Exception ex,
                                   RedirectAttributes redirectAttributes,
                                   HttpServletRequest request,
                                   HttpServletResponse response,
                                   Model model) {
        log.warn("Parâmetro inválido na requisição {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Os parâmetros informados na requisição são inválidos.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handleIllegalArgument(IllegalArgumentException ex,
                                        RedirectAttributes redirectAttributes,
                                        HttpServletRequest request,
                                        HttpServletResponse response,
                                        Model model) {
        log.warn("Argumento inválido em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Os parâmetros informados na requisição são inválidos.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public String handleMissingParam(MissingServletRequestParameterException ex,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request,
                                     HttpServletResponse response,
                                     Model model) {
        log.warn("Parâmetro ausente em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.BAD_REQUEST, "Parâmetro ausente",
                "Um parâmetro obrigatório não foi informado na requisição.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public String handleUnreadableMessage(HttpMessageNotReadableException ex,
                                          RedirectAttributes redirectAttributes,
                                          HttpServletRequest request,
                                          HttpServletResponse response,
                                          Model model) {
        log.warn("Corpo da requisição ilegível em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.BAD_REQUEST, "Dados inválidos",
                "Os dados enviados na requisição não podem ser lidos. Verifique o formato e tente novamente.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public String handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex,
                                         RedirectAttributes redirectAttributes,
                                         HttpServletRequest request,
                                         HttpServletResponse response,
                                         Model model) {
        log.warn("Método HTTP não permitido em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.METHOD_NOT_ALLOWED, "Método não permitido",
                "O método HTTP utilizado não é permitido para este endereço.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(MultipartException.class)
    public String handleMultipartError(MultipartException ex,
                                       RedirectAttributes redirectAttributes,
                                       HttpServletRequest request,
                                       HttpServletResponse response,
                                       Model model) {
        log.warn("Falha no upload de arquivo em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.BAD_REQUEST, "Falha no upload",
                "Não foi possível processar o arquivo enviado. Verifique o formato e tente novamente.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    public String handleDatabaseUnavailable(Exception ex,
                                            RedirectAttributes redirectAttributes,
                                            HttpServletRequest request,
                                            HttpServletResponse response,
                                            Model model) {
        log.error("Banco de dados indisponível em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.SERVICE_UNAVAILABLE, "Serviço temporariamente indisponível",
                "O sistema está temporariamente indisponível. Tente novamente em alguns instantes.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public String handleConcurrentModification(ObjectOptimisticLockingFailureException ex,
                                               RedirectAttributes redirectAttributes,
                                               HttpServletRequest request,
                                               HttpServletResponse response,
                                               Model model) {
        log.warn("Atualização concorrente em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.CONFLICT, "Registro alterado por outro operador",
                "Este registro foi alterado por outro operador. Atualize a página.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(IllegalStateException.class)
    public String handleIllegalState(IllegalStateException ex,
                                     RedirectAttributes redirectAttributes,
                                     HttpServletRequest request,
                                     HttpServletResponse response,
                                     Model model) {
        log.warn("Estado inválido em {}: {}", request.getRequestURI(), ex.getMessage());
        return responderErro(HttpStatus.CONFLICT, "Conflito de operação", ex.getMessage(),
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String handleDataIntegrity(DataIntegrityViolationException ex,
                                      RedirectAttributes redirectAttributes,
                                      HttpServletRequest request,
                                      HttpServletResponse response,
                                      Model model) {
        if (ehDuplicidadeCpfPaciente(ex, request)) {
            log.warn("Tentativa concorrente de cadastrar CPF já existente em paciente internado.");
            return responderErro(HttpStatus.CONFLICT, "CPF já cadastrado",
                    "Já existe um paciente internado cadastrado com este CPF.",
                    redirectAttributes, request, response, model);
        }
        log.error("Violação de integridade no banco de dados em {}", request.getRequestURI(), ex);
        return responderErro(HttpStatus.CONFLICT, "Conflito de dados",
                "Não foi possível concluir a operação devido a um conflito de dados ou registro vinculado.",
                redirectAttributes, request, response, model);
    }

    private boolean ehDuplicidadeCpfPaciente(DataIntegrityViolationException ex, HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null || !uri.startsWith("/internacao/paciente")) {
            return false;
        }
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sqlException
                    && (sqlException.getErrorCode() == 1062 || "23505".equals(sqlException.getSQLState()))) {
                return true;
            }
            String mensagem = causa.getMessage();
            if (mensagem != null && (mensagem.toLowerCase().contains("duplicate")
                    || mensagem.toLowerCase().contains("unique constraint"))) {
                return true;
            }
        }
        return false;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSize(MaxUploadSizeExceededException ex,
                                      RedirectAttributes redirectAttributes,
                                      HttpServletRequest request,
                                      HttpServletResponse response,
                                      Model model) {
        log.warn("Arquivo excedeu o tamanho máximo permitido: {}", ex.getMessage());
        return responderErro(HttpStatus.PAYLOAD_TOO_LARGE, "Arquivo muito grande",
                "O arquivo enviado excede o tamanho máximo permitido pelo servidor.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public String handleNotFound(NoResourceFoundException ex,
                                 RedirectAttributes redirectAttributes,
                                 HttpServletRequest request,
                                 HttpServletResponse response,
                                 Model model) {
        return responderErro(HttpStatus.NOT_FOUND, "Página não encontrada",
                "O endereço ou recurso solicitado não existe.",
                redirectAttributes, request, response, model);
    }

    @ExceptionHandler(Exception.class)
    public String handleGeneralException(Exception ex,
                                         RedirectAttributes redirectAttributes,
                                         HttpServletRequest request,
                                         HttpServletResponse response,
                                         Model model) {
        // Loga o stack trace completo no servidor, mas exibe mensagem segura ao usuário
        log.error("Erro interno inesperado na rota {} [{}]", request.getRequestURI(), request.getMethod(), ex);
        return responderErro(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno do sistema",
                "Ocorreu uma falha inesperada ao processar sua solicitação. Tente novamente ou contate o suporte.",
                redirectAttributes, request, response, model);
    }
}