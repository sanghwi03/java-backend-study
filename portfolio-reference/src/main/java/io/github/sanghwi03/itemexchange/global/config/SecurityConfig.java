package io.github.sanghwi03.itemexchange.global.config;

import io.github.sanghwi03.itemexchange.global.security.JwtAuthenticationFilter;
import io.github.sanghwi03.itemexchange.global.security.JwtProvider;
import io.github.sanghwi03.itemexchange.global.security.SecurityErrorResponder;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 누가 어떤 API를 부를 수 있는지 정하는 곳.
 * - 세션을 쓰지 않는다(STATELESS). 매 요청의 JWT만 본다 → 서버를 여러 대로 늘려도 로그인 상태가 공유된다.
 * - 위에서부터 순서대로 매칭되므로, 구체적인 규칙을 먼저 쓴다.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtProvider jwtProvider;
    private final SecurityErrorResponder securityErrorResponder;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/actuator/health/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login", "/api/auth/reissue")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/listings/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/items", "/api/listings", "/api/listings/{listingId}",
                                "/api/rankings/top", "/api/rankings/top/db").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(securityErrorResponder)
                        .accessDeniedHandler(securityErrorResponder))
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 비밀번호는 BCrypt로 단방향 해시해서 저장한다. (같은 비밀번호도 매번 다른 해시: salt 포함) */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
