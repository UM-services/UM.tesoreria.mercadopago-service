package um.tesoreria.mercadopago.configuration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PermisoEvaluator {

    private final RestClient restClient;
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    public PermisoEvaluator(
            @Value("${app.core.base-url:http://tesoreria-core-service:8092/api/tesoreria/core}") String coreBaseUrl) {
        this.restClient = RestClient.builder().baseUrl(coreBaseUrl).build();
    }

    public boolean puede(Long userId, String token, String clave) {
        if (userId == null || token == null || token.isBlank() || clave == null) {
            return false;
        }
        Set<String> permisos = permisos(userId, token);
        return permisos.contains(clave);
    }

    private Set<String> permisos(Long userId, String token) {
        long now = System.currentTimeMillis();
        Cached cached = cache.get(userId);
        if (cached != null && cached.expiresAt > now) {
            return cached.permisos;
        }
        try {
            PermisoResponse response = restClient.get()
                    .uri("/permisoEfectivo/usuario/{userId}", userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(PermisoResponse.class);
            Set<String> permisos = response == null || response.permisos() == null
                    ? Set.of()
                    : Set.copyOf(response.permisos());
            cache.put(userId, new Cached(permisos, now + 60_000));
            return permisos;
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    public record PermisoResponse(List<String> permisos) {
    }

    private record Cached(Set<String> permisos, long expiresAt) {
    }
}
