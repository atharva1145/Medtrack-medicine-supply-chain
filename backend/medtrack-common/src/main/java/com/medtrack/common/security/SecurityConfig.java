package com.medtrack.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medtrack.common.exception.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] OPERATOR_ROLES = {
            "PHARMACY_ADMIN", "HOSPITAL_ADMIN", "DISTRIBUTOR", "SYSTEM_ADMIN"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtFilter,
            ObjectMapper objectMapper) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .headers(h -> h.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            objectMapper.writeValue(res.getOutputStream(),
                                    ApiError.of(401, "Unauthorized", "Authentication required for this operation"));
                        })
                        .accessDeniedHandler((req, res, ex) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            objectMapper.writeValue(res.getOutputStream(),
                                    ApiError.of(403, "Forbidden", ex.getMessage()));
                        }))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/actuator/**", "/h2-console/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/dashboard/**",
                                "/api/organizations/**",
                                "/api/geocode",
                                "/api/medicines/**",
                                "/api/batches/**",
                                "/api/availability/**",
                                "/api/transfers/**",
                                "/api/forecast/**",
                                "/api/alerts/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/users/**").hasRole("SYSTEM_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/users/**").hasRole("SYSTEM_ADMIN")
                        .requestMatchers(HttpMethod.POST,
                                "/api/organizations/**",
                                "/api/medicines/**",
                                "/api/batches/**",
                                "/api/transfers/**",
                                "/api/alerts/**").hasAnyRole(OPERATOR_ROLES)
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
