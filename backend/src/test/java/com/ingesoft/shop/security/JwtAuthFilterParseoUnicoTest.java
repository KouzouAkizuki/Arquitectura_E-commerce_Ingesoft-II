package com.ingesoft.shop.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.Role;

class JwtAuthFilterParseoUnicoTest {

    private static final String EMAIL = "ana@demo.com";
    private static final String SECRETO = "secreto-de-prueba-con-32-bytes-minimos";

    private JwtTokenProvider tokenProvider;

    private JwtTokenProvider tokenProviderSpy;

    private UserDetailsService userDetailsService;

    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        org.springframework.test.util.ReflectionTestUtils.setField(tokenProvider, "secret", SECRETO);
        org.springframework.test.util.ReflectionTestUtils.setField(tokenProvider, "expirationMs", 600_000L);
        tokenProvider.init();
        tokenProviderSpy = spy(tokenProvider);

        UserDetails userDetails = org.springframework.security.core.userdetails.User
                .withUsername(EMAIL)
                .password("hash-simulado")
                .roles(Role.USER.name())
                .build();
        userDetailsService = mock(UserDetailsService.class);
        when(userDetailsService.loadUserByUsername(anyString())).thenReturn(userDetails);

        filter = new JwtAuthFilter(tokenProviderSpy, userDetailsService);
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("F6-3: una peticion con token valido parsea el JWT una sola vez")
    void doFilter_tokenValido_parseaElJwtUnaSolaVez() throws Exception {
        String token = tokenProvider.generateToken(new User("Ana", EMAIL, "hash", Role.USER));

        filter.doFilterInternal(peticionCon(token), new MockHttpServletResponse(), new MockFilterChain());

        verify(tokenProviderSpy, times(1)).parseAndValidate(token);
        ArgumentCaptor<String> email = ArgumentCaptor.forClass(String.class);
        verify(userDetailsService).loadUserByUsername(email.capture());
        assertThat(email.getValue()).isEqualTo(EMAIL);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    @Test
    @DisplayName("F6-3: un token invalido se procesa una sola vez y no autentica")
    void doFilter_tokenInvalido_noAutentica() throws Exception {
        filter.doFilterInternal(peticionCon("token-invalido"), new MockHttpServletResponse(),
                new MockFilterChain());

        verify(tokenProviderSpy, times(1)).parseAndValidate("token-invalido");
        verify(userDetailsService, times(0)).loadUserByUsername(anyString());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private MockHttpServletRequest peticionCon(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cart");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}