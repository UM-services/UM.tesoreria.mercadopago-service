package um.tesoreria.mercadopago.configuration.security;

import org.springframework.context.annotation.Bean;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cadena de Spring Security permisiva: la autenticación real la hace
 * JwtAuthenticationFilter (JWT o token interno de servicio). Se evita la cadena
 * por defecto de Boot y Basic Auth de Swagger.
 */
@Configuration
@EnableWebSecurity
public class PermissiveSecurityConfig {
    @Bean
    public UserDetailsService userDetailsService() {
        // Sin usuarios en memoria: la autenticación la resuelven JWT/servicio y API key.
        return new InMemoryUserDetailsManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
