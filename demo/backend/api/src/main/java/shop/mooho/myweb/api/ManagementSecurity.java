package shop.mooho.myweb.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ManagementSecurity {
    @Bean @Order(1)
    SecurityFilterChain managementFilterChain(HttpSecurity http,
            @Value("${management.server.port:8081}") int port) throws Exception {
        return http.securityMatcher(request -> request.getLocalPort() == port)
            .authorizeHttpRequests(r -> r
                .requestMatchers(org.springframework.http.HttpMethod.GET,
                    "/actuator/health", "/actuator/prometheus").permitAll()
                .anyRequest().denyAll())
            .sessionManagement(s -> s.sessionCreationPolicy(
                org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
            .build();
    }
}
