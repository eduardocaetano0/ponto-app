package br.com.ponto.servidor.config;

import br.com.ponto.servidor.terminal.TerminalChaveFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfException;

import java.time.Clock;
import java.util.List;

@Configuration
public class SegurancaConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** API do celular: sem sessão, sem CSRF, só com a chave do terminal. */
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, @Value("${ponto.terminal.chave:}") String chave) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .addFilterBefore(new TerminalChaveFilter(chave), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** Painel do RH: login com usuário e senha. */
    @Bean
    @Order(2)
    SecurityFilterChain painel(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        // /error liberado: senão o erro da API (401/409/422) vira redirect para /login.
                        .requestMatchers("/login", "/css/**", "/saude", "/error").permitAll()
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/painel", true).permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?saiu"))
                // O site reiniciou (Render acordou ou publicou) e a sessão sumiu: o formulário aberto chega com
                // um token CSRF velho. Em vez da página de erro 403, volta ao login com aviso. Nada é gravado.
                .exceptionHandling(e -> e.accessDeniedHandler((req, res, ex) -> {
                    if (ex instanceof CsrfException) res.sendRedirect(req.getContextPath() + "/login?expirou");
                    else new AccessDeniedHandlerImpl().handle(req, res, ex);
                }));
        return http.build();
    }

    @Bean
    PasswordEncoder senhas() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService usuarios(PainelProperties props, PasswordEncoder senhas) {
        if (props.usuarios().isEmpty()) {
            throw new IllegalStateException(
                    "Nenhum usuário do painel configurado. Defina PONTO_PAINEL_USUARIOS_<NOME>=<senha>.");
        }
        List<UserDetails> lista = props.usuarios().entrySet().stream()
                .map(e -> User.withUsername(e.getKey()).password(senhas.encode(e.getValue())).roles("RH").build())
                .toList();
        return new InMemoryUserDetailsManager(lista);
    }
}
