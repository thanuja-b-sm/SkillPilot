package com.skillpilot.config;

import com.skillpilot.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final com.skillpilot.security.JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final com.skillpilot.security.CustomAccessDeniedHandler customAccessDeniedHandler;
    private final com.skillpilot.security.MaintenanceFilter maintenanceFilter;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            com.skillpilot.security.JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
            com.skillpilot.security.CustomAccessDeniedHandler customAccessDeniedHandler,
            com.skillpilot.security.MaintenanceFilter maintenanceFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.customAccessDeniedHandler = customAccessDeniedHandler;
        this.maintenanceFilter = maintenanceFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(customAccessDeniedHandler)
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/health").permitAll()
                .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/forgot-password", "/api/auth/reset-password", "/api/auth/verify-email", "/api/auth/resend-verification").permitAll()
                .requestMatchers("/api/analytics/events").permitAll()
                .requestMatchers("/api/ai/**").authenticated()
                .requestMatchers("/api/auth/me").authenticated()
                .requestMatchers("/api/user/**").authenticated()
                .requestMatchers("/api/careers/matches/**").authenticated()
                .requestMatchers("/api/careers/recommendation-history/**").authenticated()
                .requestMatchers("/api/careers/*/skill-gap").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/careers/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/questionnaire/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/skills/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/skills/relevant").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers(
    "/swagger-ui.html",
    "/swagger-ui/**",
    "/v3/api-docs",
    "/v3/api-docs/**",
    "/webjars/**"
).permitAll()
                .anyRequest().authenticated()
                
            );

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterAfter(maintenanceFilter, JwtAuthenticationFilter.class);

        return http.build();
    }
}
