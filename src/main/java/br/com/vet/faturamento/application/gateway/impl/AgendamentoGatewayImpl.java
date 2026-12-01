package br.com.vet.faturamento.application.gateway.impl;

import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
import br.com.vet.faturamento.application.gateway.AgendamentoGateway;
import br.com.vet.faturamento.infrastructure.security.AuthorizationHeaderProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Component
public class AgendamentoGatewayImpl implements AgendamentoGateway {

    private static final String AGENDADO = "AGENDADO";
    private static final String AGUARDANDO_ATENDIMENTO = "AGUARDANDO_ATENDIMENTO";
    private static final String ATENDIMENTO_REALIZADO = "ATENDIMENTO_REALIZADO";
    private static final String CONCLUIDO = "CONCLUIDO";
    private static final String CANCELADO = "CANCELADO";

    private final RestClient restClient;
    private final AuthorizationHeaderProvider authorizationHeaderProvider;

    public AgendamentoGatewayImpl(
            RestClient.Builder restClientBuilder,
            @Value("${agendamento.service.url}") String baseUrl,
            AuthorizationHeaderProvider authorizationHeaderProvider
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl.replaceAll("/+$", "")).build();
        this.authorizationHeaderProvider = authorizationHeaderProvider;
    }

    @Override
    public void concluir(Long agendamentoId) {
        String status = buscarStatus(agendamentoId);

        if (CONCLUIDO.equals(status)) {
            return;
        }
        if (CANCELADO.equals(status)) {
            throw new BusinessException("Não é possível concluir um agendamento cancelado");
        }

        // Normaliza a máquina de estados: o pagamento pode chegar antes de o
        // evento atendimento.realizado atualizar o agendamento.
        if (AGENDADO.equals(status)) {
            alterarStatus(agendamentoId, AGUARDANDO_ATENDIMENTO);
            alterarStatus(agendamentoId, ATENDIMENTO_REALIZADO);
        } else if (AGUARDANDO_ATENDIMENTO.equals(status)) {
            alterarStatus(agendamentoId, ATENDIMENTO_REALIZADO);
        }

        alterarStatus(agendamentoId, CONCLUIDO);
    }

    private String buscarStatus(Long agendamentoId) {
        try {
            AgendamentoResponse response = restClient.get()
                    .uri("/api/v1/agendamentos/{id}", agendamentoId)
                    .headers(this::autenticar)
                    .retrieve()
                    .body(AgendamentoResponse.class);

            if (response == null || response.status() == null) {
                throw new BusinessException("Não foi possível consultar o agendamento " + agendamentoId);
            }
            return response.status();
        } catch (RestClientResponseException exception) {
            tratarErro(exception, agendamentoId);
            throw new BusinessException("Falha ao consultar o serviço de agendamento");
        } catch (ResourceAccessException exception) {
            throw new BusinessException("Serviço de agendamento indisponível");
        }
    }

    private void alterarStatus(Long agendamentoId, String novoStatus) {
        try {
            restClient.patch()
                    .uri("/api/v1/agendamentos/{id}/status", agendamentoId)
                    .headers(this::autenticar)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("status", novoStatus))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            tratarErro(exception, agendamentoId);
            throw new BusinessException(
                    "Falha ao alterar o status do agendamento " + agendamentoId + " para " + novoStatus);
        } catch (ResourceAccessException exception) {
            throw new BusinessException("Serviço de agendamento indisponível");
        }
    }

    private void tratarErro(RestClientResponseException exception, Long agendamentoId) {
        int status = exception.getStatusCode().value();
        if (status == 404) {
            throw new ResourceNotFoundException("Agendamento não encontrado: " + agendamentoId);
        }
        if (status == 401 || status == 403) {
            throw new AccessDeniedException("Acesso negado pelo serviço de agendamento");
        }
    }

    private void autenticar(HttpHeaders headers) {
        String authorization = authorizationHeaderProvider.current();
        if (authorization != null) {
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
        }
    }

    private record AgendamentoResponse(Long id, String status) {
    }
}
