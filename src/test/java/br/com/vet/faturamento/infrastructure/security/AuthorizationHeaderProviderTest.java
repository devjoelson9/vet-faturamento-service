package br.com.vet.faturamento.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorizationHeaderProviderTest {

    private final AuthorizationHeaderProvider provider = new AuthorizationHeaderProvider();

    @AfterEach
    void limparContexto() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void repassaTokenDoUsuarioDaRequisicaoAtual() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token-do-usuario");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(provider.current()).isEqualTo("Bearer token-do-usuario");
    }

    @Test
    void retornaNuloQuandoNaoHaRequisicaoEmAndamento() {
        RequestContextHolder.resetRequestAttributes();

        assertThat(provider.current()).isNull();
    }

    @Test
    void retornaNuloQuandoRequisicaoNaoTemAuthorization() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        assertThat(provider.current()).isNull();
    }

    @Test
    void retornaNuloQuandoCabecalhoNaoUsaBearer() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpzZW5oYQ==");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(provider.current()).isNull();
    }
}
