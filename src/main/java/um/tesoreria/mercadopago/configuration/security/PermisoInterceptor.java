package um.tesoreria.mercadopago.configuration.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

@RequiredArgsConstructor
public class PermisoInterceptor implements HandlerInterceptor {

    private final PermisoEvaluator evaluator;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequierePermiso requiere = resolve(handlerMethod);
        if (requiere == null) {
            return true;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token requerido");
        }
        boolean service = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SERVICE".equals(a.getAuthority()));
        if (service && requiere.permitirServicio()) {
            return true;
        }
        Long userId;
        try {
            userId = Long.valueOf(authentication.getName());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Permiso requerido: " + requiere.value());
        }
        Object token = request.getAttribute(JwtAuthenticationFilter.TOKEN_ATTRIBUTE);
        if (!(token instanceof String rawToken)
                || !evaluator.puede(userId, rawToken, requiere.value())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Permiso requerido: " + requiere.value());
        }
        return true;
    }

    private RequierePermiso resolve(HandlerMethod handlerMethod) {
        RequierePermiso onMethod = handlerMethod.getMethodAnnotation(RequierePermiso.class);
        return onMethod != null ? onMethod : handlerMethod.getBeanType().getAnnotation(RequierePermiso.class);
    }
}
