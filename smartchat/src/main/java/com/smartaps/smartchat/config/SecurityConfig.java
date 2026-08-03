package com.smartaps.smartchat.config;

import com.smartaps.smartchat.service.UserDetailsServiceImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final AuthenticationFilter authenticationFilter;
    private final AuthEntryPoint exceptionHandler;

    public SecurityConfig(
            AuthenticationFilter authenticationFilter,
            AuthEntryPoint exceptionHandler) {

        this.authenticationFilter = authenticationFilter;
        this.exceptionHandler = exceptionHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            UserDetailsServiceImpl userDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration)
            throws Exception {

        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider)
            throws Exception {

        http
                // API REST avec JWT : pas de formulaire CSRF
                .csrf(csrf -> csrf.disable())

                // Autorise les futures requêtes depuis un front React/Vue
                .cors(Customizer.withDefaults())

                // Aucun état d'authentification stocké côté serveur
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Authentification basée sur UserDetailsService + BCrypt
                .authenticationProvider(authenticationProvider)

                .authorizeHttpRequests(auth -> auth

                        // Connexion administrateur
                        .requestMatchers(
                                HttpMethod.POST,
                                "/login",
                                "/api/auth/login")
                        .permitAll()

                        // Webhook public recevant les messages SMS/WhatsApp
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/messages/**")
                        .permitAll()

                        // Éventuelles requêtes OPTIONS du navigateur
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Toutes les autres routes nécessitent un JWT
                        .anyRequest().authenticated())

                // Vérification du JWT avant l'authentification standard
                .addFilterBefore(
                        authenticationFilter,
                        UsernamePasswordAuthenticationFilter.class)

                // Réponse personnalisée lorsqu'un utilisateur n'est pas authentifié
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(exceptionHandler));

        return http.build();
    }
}