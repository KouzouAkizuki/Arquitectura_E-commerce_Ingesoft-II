package com.ingesoft.shop.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Date;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.Role;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtTokenProviderTest {

    private static final String SECRETO_VALIDO = "secreto-de-prueba-con-32-bytes-minimos";
    private static final String OTRO_SECRETO = "otro-secreto-totalmente-distinto-32b!";
    private static final String EMAIL = "ana@demo.com";

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "secret", SECRETO_VALIDO);
        ReflectionTestUtils.setField(provider, "expirationMs", 3_600_000L);
        provider.init();
    }

    @Test
    @DisplayName("F6-3: un token valido se parsea y devuelve el email del subject")
    void parseAndValidate_tokenValido_devuelveClaims() {
        String token = provider.generateToken(usuario());

        Claims claims = provider.parseAndValidate(token).orElseThrow();

        assertThat(claims.getSubject()).isEqualTo(EMAIL);
        assertThat(claims.get(JwtTokenProvider.ROLE_CLAIM)).isEqualTo(Role.USER.name());
    }

    @Test
    @DisplayName("F6-3: un token firmado con otro secreto se rechaza (Optional vacio)")
    void parseAndValidate_firmadoConOtroSecreto_devuelveVacio() {
        String token = Jwts.builder()
                .subject(EMAIL)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(Keys.hmacShaKeyFor(OTRO_SECRETO.getBytes()))
                .compact();

        assertThat(provider.parseAndValidate(token)).isEmpty();
    }

    @Test
    @DisplayName("F6-3: un token expirado se rechaza (Optional vacio)")
    void parseAndValidate_expirado_devuelveVacio() {
        String token = Jwts.builder()
                .subject(EMAIL)
                .issuedAt(new Date(System.currentTimeMillis() - 120_000L))
                .expiration(new Date(System.currentTimeMillis() - 60_000L))
                .signWith(Keys.hmacShaKeyFor(SECRETO_VALIDO.getBytes()))
                .compact();

        assertThat(provider.parseAndValidate(token)).isEmpty();
    }

    @Test
    @DisplayName("F6-3: un token malformado no lanza excepcion al validarse")
    void parseAndValidate_malformado_devuelveVacio() {
        assertThat(provider.parseAndValidate("no-es-un-jwt")).isEmpty();
        assertThat(provider.parseAndValidate("")).isEmpty();
    }

    @Test
    @DisplayName("F1-2: el arranque sigue rechazando un secreto ausente o corto")
    void init_secretoCorto_fallaElArranque() {
        JwtTokenProvider corto = new JwtTokenProvider();
        ReflectionTestUtils.setField(corto, "secret", "corto");
        ReflectionTestUtils.setField(corto, "expirationMs", 1000L);

        assertThatThrownBy(corto::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    private User usuario() {
        return new User("Ana", EMAIL, "hash-simulado", Role.USER);
    }
}