package br.com.vet.faturamento.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String SECRET = "chave-de-teste-do-faturamento-com-tamanho-suficiente-hs256";
    private static final String OUTRO_SECRET = "outra-chave-de-teste-do-faturamento-tambem-suficiente-hs256";

    private final SecretKey secretKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    private final JwtTokenProvider provider = new JwtTokenProvider(SECRET);

    @Test
    void extraiEmailDoToken() {
        String token = tokenPadrao().compact();

        assertThat(provider.extractEmail(token)).isEqualTo("recepcao@vet.com");
    }

    @Test
    void extraiUsuarioIdNumerico() {
        String token = tokenPadrao().claim("usuarioId", 42).compact();

        assertThat(provider.extractUserId(token)).isEqualTo(42L);
    }

    @Test
    void extraiUsuarioIdComoTexto() {
        String token = tokenPadrao().claim("usuarioId", "42").compact();

        assertThat(provider.extractUserId(token)).isEqualTo(42L);
    }

    @Test
    void retornaNuloQuandoUsuarioIdEstaAusenteOuEmBranco() {
        assertThat(provider.extractUserId(tokenPadrao().compact())).isNull();
        assertThat(provider.extractUserId(tokenPadrao().claim("usuarioId", " ").compact())).isNull();
    }

    @Test
    void extraiRolesDoToken() {
        String token = tokenPadrao().claim("roles", List.of("RECEPCIONISTA", "ADMIN")).compact();

        assertThat(provider.extractRoles(token)).containsExactlyInAnyOrder("RECEPCIONISTA", "ADMIN");
    }

    @Test
    void retornaRolesVazioQuandoClaimAusente() {
        assertThat(provider.extractRoles(tokenPadrao().compact())).isEmpty();
    }

    @Test
    void identificaAccessToken() {
        assertThat(provider.isAccessToken(tokenPadrao().claim("type", "access").compact())).isTrue();
        assertThat(provider.isAccessToken(tokenPadrao().compact())).isTrue();
        assertThat(provider.isAccessToken(tokenPadrao().claim("type", "refresh").compact())).isFalse();
    }

    @Test
    void validaTokenAssinadoComOMesmoSegredo() {
        assertThat(provider.validateToken(tokenPadrao().compact())).isTrue();
    }

    @Test
    void invalidaTokenAssinadoComOutroSegredo() {
        String token = Jwts.builder()
                .subject("recepcao@vet.com")
                .signWith(Keys.hmacShaKeyFor(OUTRO_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void invalidaTokenExpirado() {
        String token = Jwts.builder()
                .subject("recepcao@vet.com")
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .signWith(secretKey)
                .compact();

        assertThat(provider.validateToken(token)).isFalse();
    }

    @Test
    void invalidaTokenMalformado() {
        assertThat(provider.validateToken("nao-e-um-jwt")).isFalse();
    }

    private io.jsonwebtoken.JwtBuilder tokenPadrao() {
        return Jwts.builder()
                .subject("recepcao@vet.com")
                .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                .signWith(secretKey);
    }
}
