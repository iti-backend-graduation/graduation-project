package com.bm.copilot.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Turns security refusals into the standard ApiError JSON by handing them to GlobalExceptionHandler:
 * missing or invalid token -> 401, authenticated but not allowed -> 403.
 * <p>
 * A refusal made by a URL rule happens here, in the security filter, so it never reaches the MVC hook that audits
 * refusals made by @PreAuthorize. It is audited here instead; the two paths never both handle the same refusal.
 */
@Component
class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final HandlerExceptionResolver resolver;
    private final SecurityAuditor auditor;

    SecurityErrorHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
                         SecurityAuditor auditor) {
        this.resolver = resolver;
        this.auditor = auditor;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) {
        response.setHeader("WWW-Authenticate", "Bearer");
        resolver.resolveException(request, response, null, exception);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) {
        auditor.accessDenied(request);
        resolver.resolveException(request, response, null, exception);
    }
}
