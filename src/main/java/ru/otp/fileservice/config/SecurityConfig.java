package ru.otp.fileservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.*;

/**
 * Конфигурация безопасности для файлового сервиса.
 *
 * <p>Реализует OAuth2 Resource Server с JWT‑аутентификацией и ролевой моделью на базе Keycloak.</p>
 *
 * <p>Основные задачи:</p>
 * <ul>
 *   <li>извлечение прав доступа из стандартных scope’ов и клиентских ролей Keycloak;</li>
 *   <li>настройка stateless‑безопасности для REST‑API (JWT без серверных сессий);</li>
 *   <li>разграничение доступа к эндпоинтам по ролям чтения/записи файлов.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Идентификатор клиента в Keycloak, используемый для извлечения ролей
     * из {@code resource_access.<clientId>.roles}.
     */
    private static final String CLIENT_ID = "file-service-api";

    /**
     * Извлекает коллекцию GrantedAuthority из JWT.
     *
     * <p>Комбинирует два источника:</p>
     * <ul>
     *   <li>стандартные authorities на основе scope’ов (через {@link JwtGrantedAuthoritiesConverter});</li>
     *   <li>клиентские роли из {@code resource_access.file-service-api.roles},
     *   маппируя их в вид {@code ROLE_<ROLE_NAME>}.</li>
     * </ul>
     *
     * @param jwt токен JWT, выданный провайдером (например, Keycloak)
     * @return коллекция полномочий, используемых Spring Security при авторизации
     */
    private static Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        // 1. Стандартные scope'ы (SCOPE_xxx)
        JwtGrantedAuthoritiesConverter scopesConverter = new JwtGrantedAuthoritiesConverter();
        Collection<GrantedAuthority> authorities = new ArrayList<>(scopesConverter.convert(jwt));

        // 2. Роли клиента из resource_access.file-service-api.roles
        Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
        if (resourceAccess != null) {
            Object clientObj = resourceAccess.get(CLIENT_ID);
            if (clientObj instanceof Map<?, ?> clientMap) {
                Object rolesObj = clientMap.get("roles");
                if (rolesObj instanceof Collection<?> roles) {
                    for (Object r : roles) {
                        if (r instanceof String roleName) {
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + roleName));
                        }
                    }
                }
            }
        }

        return authorities;
    }

    /**
     * Определяет фильтрационную цепочку безопасности для HTTP‑запросов.
     *
     * <p>Ключевые настройки:</p>
     * <ul>
     *   <li>CSRF отключен, сессии не создаются (stateless);</li>
     *   <li>эндпоинты Actuator и Swagger доступны без аутентификации;</li>
     *   <li>операции записи файлов (upload/compress) доступны только с ролью {@code ROLE_FILE_WRITE};</li>
     *   <li>операции чтения/просмотра доступны ролям {@code ROLE_FILE_READ} или {@code ROLE_FILE_WRITE};</li>
     *   <li>все прочие запросы требуют аутентифицированного JWT.</li>
     * </ul>
     *
     * @param http объект конфигурации {@link HttpSecurity}
     * @return сконфигурированная {@link SecurityFilterChain}
     * @throws Exception при ошибках конфигурации безопасности
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        JwtAuthenticationConverter jwtAuthConverter = new JwtAuthenticationConverter();
        jwtAuthConverter.setJwtGrantedAuthoritiesConverter(SecurityConfig::extractAuthorities);

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authz -> authz
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        .requestMatchers("/api/files/upload", "/api/pdf/upload", "/api/pdf-compress/**")
                        .hasAuthority("ROLE_FILE_WRITE")

                        .requestMatchers("/api/files/**", "/api/pdf/**")
                        .hasAnyAuthority("ROLE_FILE_READ", "ROLE_FILE_WRITE")

                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthConverter))
                );

        return http.build();
    }
}
