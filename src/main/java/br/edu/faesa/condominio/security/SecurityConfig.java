package br.edu.faesa.condominio.security;

import br.edu.faesa.condominio.domain.Enums.Perfil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/**
 * Autenticação por sessão e controle de acesso por perfil (RNF01 a RNF03). Cada área da aplicação
 * só é acessível ao perfil correspondente (princípio do menor privilégio); a proteção contra CSRF
 * do Spring Security fica ativa em todos os formulários.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(acesso -> acesso
                .requestMatchers("/login", "/cadastro", "/cadastro/**", "/css/**", "/vendor/**", "/img/**",
                        "/favicon.ico", "/error", "/h2-console/**").permitAll()
                .requestMatchers("/morador/**").hasRole(Perfil.MORADOR.name())
                .requestMatchers("/sindico/**").hasRole(Perfil.SINDICO.name())
                .requestMatchers("/prestador/**").hasRole(Perfil.PRESTADOR.name())
                .requestMatchers("/portaria/**").hasRole(Perfil.PORTARIA.name())
                .requestMatchers("/admin/**").hasRole(Perfil.ADMIN.name())
                .anyRequest().authenticated())
            .formLogin(login -> login
                .loginPage("/login")
                .usernameParameter("email")
                .passwordParameter("senha")
                .successHandler(sucessoPorPerfil())
                .failureHandler(falhaDeLogin())
                .permitAll())
            .logout(sair -> sair
                .logoutUrl("/sair")
                .logoutSuccessUrl("/login?saiu")
                .permitAll())
            // O console do H2 (somente no perfil demo) usa frames e não envia token CSRF.
            .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        return http.build();
    }

    /** RF01: após o login, cada usuário vai para a área do seu perfil. */
    private AuthenticationSuccessHandler sucessoPorPerfil() {
        return (request, response, authentication) -> {
            UsuarioLogado usuario = (UsuarioLogado) authentication.getPrincipal();
            response.sendRedirect(request.getContextPath() + areaDoPerfil(usuario.getPerfil()));
        };
    }

    private AuthenticationFailureHandler falhaDeLogin() {
        return (request, response, exception) -> {
            String motivo = exception instanceof DisabledException ? "pendente" : "erro";
            response.sendRedirect(request.getContextPath() + "/login?" + motivo);
        };
    }

    public static String areaDoPerfil(Perfil perfil) {
        return switch (perfil) {
            case MORADOR -> "/morador";
            case SINDICO -> "/sindico";
            case PRESTADOR -> "/prestador";
            case PORTARIA -> "/portaria";
            case ADMIN -> "/admin";
        };
    }
}
