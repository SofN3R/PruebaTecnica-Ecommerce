package ecommerce.pruebaTecnicaTGS.config;

import ecommerce.pruebaTecnicaTGS.security.AuthenticatedUserDetails;
import ecommerce.pruebaTecnicaTGS.service.AuditLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AuditLogInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AuditLogInterceptor.class);

    private final AuditLogService auditLogService;

    public AuditLogInterceptor(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception exception
    ) {
        if (exception != null || response.getStatus() < 200 || response.getStatus() >= 300) {
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUserDetails user)) {
            return;
        }

        String method = request.getMethod();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        Event event = resolveEvent(path, method, response.getHeader("Location"), user.getUserId());
        if (event == null || event.entityId() == null) {
            return;
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("method", method);
        details.put("path", path);
        details.put("status", response.getStatus());

        try {
            auditLogService.record(user, event.action(), event.entityName(), event.entityId(), details);
        } catch (RuntimeException auditException) {
            log.error("No fue posible guardar el evento de auditoría para {} {}", method, path, auditException);
        }
    }

    private Event resolveEvent(String path, String method, String location, Long actorId) {
        String[] segments = Arrays.stream(path.split("/"))
                .filter(segment -> !segment.isBlank())
                .toArray(String[]::new);
        if (segments.length < 2 || !"api".equals(segments[0])) {
            return null;
        }

        if ("auth".equals(segments[1]) && segments.length > 2 && "login".equals(segments[2])
                && "POST".equals(method)) {
            return new Event("LOGIN", "AUTHENTICATION", actorId);
        }
        if (!"POST".equals(method) && !"PUT".equals(method)
                && !"PATCH".equals(method) && !"DELETE".equals(method)) {
            return null;
        }

        String entityName;
        if ("products".equals(segments[1])) {
            entityName = segments.length > 3 && "variants".equals(segments[3]) ? "VARIANT" : "PRODUCT";
        } else if ("categories".equals(segments[1])) {
            entityName = "CATEGORY";
        } else if ("users".equals(segments[1])) {
            entityName = "USER";
        } else if ("orders".equals(segments[1])) {
            entityName = "ORDER";
        } else {
            return null;
        }

        Long entityId = lastNumericSegment(location);
        if (entityId == null) {
            entityId = lastNumericSegment(path);
        }
        if (entityId == null) {
            return null;
        }

        String action = switch (method) {
            case "POST" -> "CREATE";
            case "DELETE" -> "ORDER".equals(entityName) ? "CANCEL" : "DELETE";
            default -> path.endsWith("/status") ? "UPDATE_STATUS" : "UPDATE";
        };
        return new Event(action, entityName, entityId);
    }

    private Long lastNumericSegment(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        String[] segments = path.split("/");
        for (int index = segments.length - 1; index >= 0; index--) {
            try {
                return Long.valueOf(segments[index]);
            } catch (NumberFormatException ignored) {
                // Ignore non-ID path segments such as "status" and "variants".
            }
        }
        return null;
    }

    private record Event(String action, String entityName, Long entityId) {
    }
}
