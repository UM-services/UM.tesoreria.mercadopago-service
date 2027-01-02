package um.tesoreria.mercadopago.configuration.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@ConditionalOnProperty(name = "app.security.enabled", havingValue = "true", matchIfMissing = true)
public class SecurityConfiguration {

    @Value("${app.security.jwk-set-uri:http://tesoreria-core-service:8092/api/tesoreria/core/auth/jwks}")
    private String jwkSetUri;

    @Value("${app.security.issuer:tesoreria-core}")
    private String issuer;

    @Value("${app.security.audiences:tesoreria,tesoreria-mercadopago-service}")
    private String audiences;

    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new AudienceValidator(audiences));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilter(JwtDecoder jwtDecoder) {
        var registration = new FilterRegistrationBean<>(new JwtAuthenticationFilter(
                jwtDecoder, List.of("/actuator/health", "/actuator/health/**", "/error", "/api/tesoreria/mercadopago/payment/listener"), List.<String>of()));
        registration.addUrlPatterns("/*");
        registration.setOrder(10);
        return registration;
    }

    @Bean
    public WebMvcConfigurer permisoWebConfigurer(PermisoEvaluator permisoEvaluator) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new PermisoInterceptor(permisoEvaluator));
            }
        };
    }

    public static class AudienceValidator implements OAuth2TokenValidator<Jwt> {
        private final List<String> allowed;

        public AudienceValidator(String audiences) {
            this.allowed = List.of(audiences.split(",")).stream()
                    .map(String::trim)
                    .filter(a -> !a.isEmpty())
                    .toList();
        }

        @Override
        public OAuth2TokenValidatorResult validate(Jwt token) {
            List<String> tokenAudiences = token.getAudience();
            if (tokenAudiences != null && tokenAudiences.stream().anyMatch(allowed::contains)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "La audiencia del token no es válida", null));
        }
    }
}
