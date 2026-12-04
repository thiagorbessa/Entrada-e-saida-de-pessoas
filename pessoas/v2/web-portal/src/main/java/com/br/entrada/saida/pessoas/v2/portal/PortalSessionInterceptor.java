package com.br.entrada.saida.pessoas.v2.portal;

import com.br.entrada.saida.pessoas.v2.contracts.ActorContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class PortalSessionInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean publicRoute = path.equals("/") || path.equals("/login") || path.equals("/setup")
                || path.equals("/actuator/health") || path.startsWith("/assets/")
                || path.startsWith("/css/") || path.startsWith("/js/");
        var session = request.getSession(false);
        ActorContext actor = session == null ? null : (ActorContext) session.getAttribute("usuarioV2");
        if (!publicRoute && actor == null) {
            response.sendRedirect(request.getContextPath() + "/?sessaoExpirada=true");
            return false;
        }
        if (actor != null) request.setAttribute("usuarioLogado", actor);
        session = request.getSession(true);
        String token = (String) session.getAttribute("csrfV2");
        if (token == null) {
            token = UUID.randomUUID().toString();
            session.setAttribute("csrfV2", token);
        }
        request.setAttribute("csrfToken", token);
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            String supplied = request.getParameter("_csrf");
            if (supplied == null || !token.equals(supplied)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Token de formulário inválido. Atualize a página e tente novamente.");
                return false;
            }
        }
        return true;
    }
}