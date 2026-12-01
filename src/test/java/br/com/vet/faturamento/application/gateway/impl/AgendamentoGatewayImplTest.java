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

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AgendamentoGatewayImplTest {

    private static final String BASE_URL = "http://agendamento-service";
    private static final String AGENDAMENTO_URL = BASE_URL + "/api/v1/agendamentos/7";

    private MockRestServiceServer server;
    private AuthorizationHeaderProvider authorizationHeaderProvider;
    private AgendamentoGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        authorizationHeaderProvider = mock(AuthorizationHeaderProvider.class);
        when(authorizationHeaderProvider.current()).thenReturn("Bearer token-teste");
        gateway = new AgendamentoGatewayImpl(builder, BASE_URL + "/", authorizationHeaderProvider);
    }

    @Test
    void concluiAgendamentoAgendadoPassandoPorTodosOsStatus() {
        expectConsultaStatus("AGENDADO");
        expectAlteracaoStatus("AGUARDANDO_ATENDIMENTO");
        expectAlteracaoStatus("ATENDIMENTO_REALIZADO");
        expectAlteracaoStatus("CONCLUIDO");

        assertThatCode(() -> gateway.concluir(7L)).doesNotThrowAnyException();

        server.verify();
    }

    @Test
    void concluiAgendamentoAguardandoAtendimento() {
        expectConsultaStatus("AGUARDANDO_ATENDIMENTO");
        expectAlteracaoStatus("ATENDIMENTO_REALIZADO");
        expectAlteracaoStatus("CONCLUIDO");

        assertThatCode(() -> gateway.concluir(7L)).doesNotThrowAnyException();

        server.verify();
    }

    @Test
    void apenasConcluiAgendamentoJaRealizado() {
        expectConsultaStatus("ATENDIMENTO_REALIZADO");
        expectAlteracaoStatus("CONCLUIDO");

        assertThatCode(() -> gateway.concluir(7L)).doesNotThrowAnyException();

        server.verify();
    }

    @Test
    void naoAlteraNadaQuandoAgendamentoJaEstaConcluido() {
        expectConsultaStatus("CONCLUIDO");

        assertThatCode(() -> gateway.concluir(7L)).doesNotThrowAnyException();

        server.verify();
    }

    @Test
    void recusaConcluirAgendamentoCancelado() {
        expectConsultaStatus("CANCELADO");

        assertThatThrownBy(() -> gateway.concluir(7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cancelado");

        server.verify();
    }

    @Test
    void lancaNotFoundQuandoAgendamentoNaoExiste() {
        server.expect(requestTo(AGENDAMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> gateway.concluir(7L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Agendamento não encontrado");

        server.verify();
    }

    @Test
    void lancaAccessDeniedQuandoServicoRecusaAutorizacao() {
        server.expect(requestTo(AGENDAMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> gateway.concluir(7L))
                .isInstanceOf(AccessDeniedException.class);

        server.verify();
    }

    @Test
    void lancaBusinessExceptionQuandoRespostaNaoTemStatus() {
        server.expect(requestTo(AGENDAMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\":7}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.concluir(7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Não foi possível consultar o agendamento");

        server.verify();
    }

    @Test
    void lancaBusinessExceptionQuandoFalhaAoAlterarStatus() {
        expectConsultaStatus("AGUARDANDO_ATENDIMENTO");
        server.expect(requestTo(AGENDAMENTO_URL + "/status"))
                .andExpect(method(HttpMethod.PATCH))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> gateway.concluir(7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Falha ao alterar o status do agendamento");

        server.verify();
    }

    @Test
    void naoEnviaCabecalhoDeAutorizacaoQuandoNaoHaToken() {
        when(authorizationHeaderProvider.current()).thenReturn(null);
        server.expect(requestTo(AGENDAMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess("{\"id\":7,\"status\":\"CONCLUIDO\"}", MediaType.APPLICATION_JSON));

        assertThatCode(() -> gateway.concluir(7L)).doesNotThrowAnyException();

        server.verify();
    }

    private void expectConsultaStatus(String status) {
        server.expect(requestTo(AGENDAMENTO_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-teste"))
                .andRespond(withSuccess(
                        "{\"id\":7,\"status\":\"" + status + "\"}", MediaType.APPLICATION_JSON));
    }

    private void expectAlteracaoStatus(String status) {
        server.expect(requestTo(AGENDAMENTO_URL + "/status"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(content().json("{\"status\":\"" + status + "\"}"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-teste"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
    }
}
