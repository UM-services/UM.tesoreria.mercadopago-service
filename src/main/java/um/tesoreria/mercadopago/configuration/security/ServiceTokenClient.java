package um.tesoreria.mercadopago.configuration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Obtiene y cachea JWT de servicio de corta duración desde core (client credentials)
 * para llamadas Feign sin contexto de usuario. La audiencia surge del nombre del
 * servicio destino; destinos externos (n8n, pyafipws) no reciben token.
 */
@Component
public class ServiceTokenClient {

    private static final Map<String, String> AUDIENCES = Map.ofEntries(
            Map.entry("tesoreria-core-service", "tesoreria-core"),
            Map.entry("tesoreria-sender-service", "tesoreria-sender-service"),
            Map.entry("tesoreria-facturador-service", "tesoreria-facturador-service"),
            Map.entry("tesoreria-mercadopago-service", "tesoreria-mercadopago-service"),
            Map.entry("tesoreria-aura-service", "tesoreria-aura-service"),
            Map.entry("tesoreria-umhub-service", "tesoreria-umhub-service"),
            Map.entry("tesoreria-report-service", "tesoreria-report-service"),
            Map.entry("tesoreria-compras-service", "tesoreria-compras-service"),
            Map.entry("tesoreria-auditoria-service", "tesoreria-auditoria-service"),
            Map.entry("tesoreria-guarani-service", "tesoreria-guarani-service"));

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final Map<String, CachedToken> cache = new ConcurrentHashMap<>();

    public ServiceTokenClient(
            @Value("${app.core.base-url:http://tesoreria-core-service:8092/api/tesoreria/core}") String coreBaseUrl,
            @Value("${APP_SERVICE_CLIENT_ID:}") String clientId,
            @Value("${APP_SERVICE_CLIENT_SECRET:}") String clientSecret) {
        this.restClient = RestClient.builder().baseUrl(coreBaseUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String tokenFor(String targetServiceName) {
        if (targetServiceName == null) {
            return null;
        }
        String audience = AUDIENCES.get(targetServiceName);
        if (audience == null || clientId == null || clientId.isBlank()
                || clientSecret == null || clientSecret.isBlank()) {
            return null;
        }
        long now = System.currentTimeMillis();
        CachedToken cached = cache.get(audience);
        if (cached != null && cached.expiresAt() > now) {
            return cached.token();
        }
        try {
            TokenResponse response = restClient.post()
                    .uri("/auth/service-token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("clientId", clientId,
                            "clientSecret", clientSecret,
                            "audience", audience))
                    .retrieve()
                    .body(TokenResponse.class);
            if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
                return null;
            }
            long ttl = Math.max(5, response.expiresIn() - 30);
            cache.put(audience, new CachedToken(response.accessToken(), now + ttl * 1000));
            return response.accessToken();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private record TokenResponse(String accessToken, long expiresIn) {
    }

    private record CachedToken(String token, long expiresAt) {
    }
}
