package br.com.vet.faturamento.application.gateway.impl;

import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
import br.com.vet.faturamento.infrastructure.security.AuthorizationHeaderProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AtendimentoGatewayImplTest {

    private static final String BASE_URL = "http://clinico-service";
    private static final String ATENDIMENTO_URL = BASE_URL + "/api/v1/atendimentos/1";

    private MockRestServiceServer server;
    private AuthorizationHeaderProvider authorizationHeaderProvider;
    private AtendimentoGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        authorizationHeaderProvider = mock(AuthorizationHeaderProvider.class);
        when(authorizationHeaderProvider.current()).thenReturn("Bearer token-teste");
        gateway = new AtendimentoGatewayImpl(builder, BASE_URL, authorizationHeaderProvider);
    }

    @Test
    void buscaAtendimentoEMapeiaDadosDeFaturamento() {
        server.expect(requestTo(ATENDIMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-teste"))
                .andRespond(withSuccess("""
                        {"id":1,"agendamentoId":5,"status":"FINALIZADO","valorTotal":150.00}
                        """, MediaType.APPLICATION_JSON));

        var atendimento = gateway.buscar(1L);

        assertThat(atendimento.id()).isEqualTo(1L);
        assertThat(atendimento.agendamentoId()).isEqualTo(5L);
        assertThat(atendimento.status()).isEqualTo("FINALIZADO");
        assertThat(atendimento.valorTotal()).isEqualByComparingTo("150.00");
        server.verify();
    }

    @Test
    void lancaNotFoundQuandoAtendimentoNaoExiste() {
        server.expect(requestTo(ATENDIMENTO_URL))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> gateway.buscar(1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Atendimento não encontrado");
    }

    @Test
    void lancaAccessDeniedQuandoServicoRecusaAutorizacao() {
        server.expect(requestTo(ATENDIMENTO_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> gateway.buscar(1L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Acesso negado pelo serviço clínico");
    }

    @Test
    void lancaBusinessExceptionEmErroInesperadoDoServico() {
        server.expect(requestTo(ATENDIMENTO_URL))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> gateway.buscar(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Falha ao consultar o serviço clínico");
    }

    @Test
    void lancaBusinessExceptionQuandoRespostaVemVazia() {
        server.expect(requestTo(ATENDIMENTO_URL))
                .andRespond(withSuccess());

        assertThatThrownBy(() -> gateway.buscar(1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Não foi possível consultar o atendimento");
    }
}
