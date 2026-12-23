package com.easyticket.booking;

import static com.easyticket.booking.Store.*;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.CorsConfiguration;

@Configuration
@SecurityScheme(
  name = "bearer",
  type = SecuritySchemeType.HTTP,
  scheme = "bearer"
)
@OpenAPIDefinition(security = @SecurityRequirement(name = "bearer"))
class Security {

  @Bean
  BCryptPasswordEncoder bcrypt() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecretKeySpec key(@Value("${app.secret}") String secret) {
    if (secret.length() < 32) throw new IllegalStateException(
      "JWT_SECRET needs at least 32 random characters"
    );
    return new SecretKeySpec(
      secret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
      "HmacSHA256"
    );
  }

  @Bean
  JwtEncoder encoder(SecretKeySpec key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  JwtDecoder decoder(SecretKeySpec key, Store db) {
    var decoder = NimbusJwtDecoder.withSecretKey(key).build();
    decoder.setJwtValidator(
      new DelegatingOAuth2TokenValidator<>(
        new JwtTimestampValidator(Duration.ZERO),
        (Jwt jwt) ->
          db.count(
            "select count(*) from users where id=? and version=? and blocked=0",
            jwt.getSubject(),
            jwt.getClaim("version")
          ) == 1
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token")
              )
      )
    );
    return decoder;
  }

  @Bean
  SecurityFilterChain chain(
    HttpSecurity http,
    @Value("${app.origin}") String origin
  ) throws Exception {
    var cors = new CorsConfiguration();
    cors.setAllowedOrigins(List.of(origin));
    cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    cors.setAllowedMethods(
      List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS")
    );
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(j ->
      List.of(new SimpleGrantedAuthority("ROLE_" + j.getClaimAsString("role")))
    );
    return http
      .csrf(c -> c.disable())
      .cors(c -> c.configurationSource(r -> cors))
      .sessionManagement(s ->
        s.sessionCreationPolicy(
          org.springframework.security.config.http.SessionCreationPolicy.STATELESS
        )
      )
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/api/auth/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**",
            "/error"
          )
          .permitAll()
          .requestMatchers(
            HttpMethod.GET,
            "/", "/index.html", "/assets/**", "/art/**", "/logo.svg",
            "/explore", "/events/*", "/shows/*", "/login", "/register",
            "/forgot", "/reset", "/change", "/profile", "/notifications",
            "/staff/**", "/wishlist", "/bookings", "/bookings/*", "/tickets/*",
            "/waiting", "/About", "/Contact", "/FAQ", "/Terms", "/Privacy",
            "/healthz",
            "/api/events/**",
            "/api/shows/**",
            "/api/catalog"
          )
          .permitAll()
          .requestMatchers("/api/admin/**")
          .hasRole("ADMIN")
          .requestMatchers("/api/organizer/**", "/api/tickets/verify")
          .hasAnyRole("ORGANIZER", "ADMIN")
          .requestMatchers("/api/users/**", "/api/notifications/**")
          .authenticated()
          .anyRequest()
          .hasRole("CUSTOMER")
      )
      .oauth2ResourceServer(r ->
        r.jwt(j -> j.jwtAuthenticationConverter(converter))
      )
      .build();
  }

  static Long user() {
    var a = SecurityContextHolder.getContext().getAuthentication();
    return a == null || "anonymousUser".equals(a.getName())
      ? null
      : Long.valueOf(a.getName());
  }

  static boolean admin() {
    return SecurityContextHolder.getContext()
      .getAuthentication()
      .getAuthorities()
      .contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
  }
}
