package com.chatsphere.config;

import com.chatsphere.common.ApiPaths;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Phase 2 security baseline.
 *
 * <ul>
 *   <li>Server-side HTTP session; the session id is an HttpOnly, SameSite=Lax cookie. No token
 *       ever reaches JavaScript, so there is nothing to put in localStorage.</li>
 *   <li>CSRF via Spring Security's cookie repository (XSRF-TOKEN cookie + X-XSRF-TOKEN header),
 *       using the SPA handler so fetch-based clients never need a hidden form field.</li>
 *   <li>Unauthenticated and CSRF failures return RFC 7807 JSON, never a login redirect.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(CorsProperties.class)
public class SecurityConfig {

    private final ObjectMapper objectMapper;

    public SecurityConfig(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, CorsProperties corsProperties)
            throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfTokenRequestHandler()))
                .cors(cors -> cors.configurationSource(corsConfigurationSource(corsProperties)))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.migrateSession()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                ApiPaths.HEALTH,
                                "/actuator/health",
                                "/actuator/health/**",
                                "/error",
                                ApiPaths.AUTH + "/csrf",
                                ApiPaths.AUTH_ALIAS + "/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                ApiPaths.AUTH + "/register",
                                ApiPaths.AUTH + "/login",
                                ApiPaths.AUTH_ALIAS + "/register",
                                ApiPaths.AUTH_ALIAS + "/login").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(this::writeUnauthenticated)
                        .accessDeniedHandler(this::writeForbidden))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)));

        return http.build();
    }

    /**
     * The XSRF-TOKEN cookie, the value returned by /auth/csrf and the X-XSRF-TOKEN header all
     * carry the same raw token, so a fetch client can perform a plain double-submit. Tokens are
     * only ever exposed through cookies/headers in JSON responses, never in HTML, so the BREACH
     * masking performed by the XOR handler is not needed here.
     */
    private CsrfTokenRequestAttributeHandler csrfTokenRequestHandler() {
        CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
        // Resolve the token eagerly so the cookie is written on the first request.
        handler.setCsrfRequestAttributeName(null);
        return handler;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    private void writeUnauthenticated(HttpServletRequest request, HttpServletResponse response,
                                      org.springframework.security.core.AuthenticationException ex)
            throws IOException {
        writeProblem(request, response, 401, "unauthenticated", "Authentication required",
                "Sign in to continue.");
    }

    /**
     * CSRF failures happen before authorization, so an anonymous caller would otherwise see a 403.
     * Callers with no session get the normal 401 contract instead; signed-in callers get 403.
     */
    private void writeForbidden(HttpServletRequest request, HttpServletResponse response,
                                org.springframework.security.access.AccessDeniedException ex)
            throws IOException {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();

        boolean anonymous = authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken;

        // Public auth endpoints are reachable without a session, so a missing CSRF token there is
        // a genuine 403. Protected endpoints answer anonymous callers with the normal 401.
        boolean publicAuthEndpoint = isPublicAuthEndpoint(request.getRequestURI());

        if (anonymous && !publicAuthEndpoint) {
            writeProblem(request, response, 401, "unauthenticated", "Authentication required",
                    "Sign in to continue.");
            return;
        }

        writeProblem(request, response, 403, "forbidden", "Request rejected",
                "The request could not be verified. Refresh the page and try again.");
    }

    private boolean isPublicAuthEndpoint(String uri) {
        return uri.equals(ApiPaths.AUTH + "/login")
                || uri.equals(ApiPaths.AUTH + "/register")
                || uri.equals(ApiPaths.AUTH_ALIAS + "/login")
                || uri.equals(ApiPaths.AUTH_ALIAS + "/register");
    }

    private void writeProblem(HttpServletRequest request, HttpServletResponse response, int status,
                              String type, String title, String detail) throws IOException {
        String traceId = MDC.get("traceId");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://chatsphere.dev/problems/" + type);
        body.put("title", title);
        body.put("status", status);
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        if (traceId != null) {
            body.put("traceId", traceId);
        }

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), body);
    }

    private CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getAllowedOrigins() == null
                ? List.of()
                : properties.getAllowedOrigins());
        configuration.setAllowedMethods(List.of(
                HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(), HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
        configuration.setAllowedHeaders(List.of(
                HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "X-Request-Id",
                "X-XSRF-TOKEN"));
        configuration.setExposedHeaders(List.of("X-Request-Id"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
