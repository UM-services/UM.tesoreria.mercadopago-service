package um.tesoreria.mercadopago.configuration;

import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import um.tesoreria.mercadopago.configuration.security.ServiceTokenClient;

/**
 * Propaga la identidad del usuario (Authorization) o, sin request HTTP
 * (jobs/schedulers/Kafka), un JWT de servicio con audiencia del destino (S5).
 */
@Configuration
public class FeignAuthorizationConfig {

    @Bean
    public RequestInterceptor authorizationForwardingRequestInterceptor(ServiceTokenClient serviceTokenClient) {
        return template -> {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes servletAttributes) {
                HttpServletRequest request = servletAttributes.getRequest();
                String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
                if (authorization != null && !authorization.isBlank()) {
                    template.header(HttpHeaders.AUTHORIZATION, authorization);
                    return;
                }
            }
            String target = template.feignTarget() == null ? null : template.feignTarget().name();
            String token = serviceTokenClient.tokenFor(target);
            if (token != null) {
                template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
        };
    }
}
