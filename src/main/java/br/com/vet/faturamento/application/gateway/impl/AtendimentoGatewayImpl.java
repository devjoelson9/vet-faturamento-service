package br.com.vet.faturamento.application.gateway.impl;

import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
import br.com.vet.faturamento.application.gateway.AtendimentoFaturamento;
import br.com.vet.faturamento.application.gateway.AtendimentoGateway;
import br.com.vet.faturamento.infrastructure.security.AuthorizationHeaderProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;

@Component
public class AtendimentoGatewayImpl implements AtendimentoGateway {

    private final RestClient restClient;
    private final AuthorizationHeaderProvider authorizationHeaderProvider;

    public AtendimentoGatewayImpl(
            RestClient.Builder restClientBuilder,
            @Value("${clinico.service.url}") String baseUrl,
            AuthorizationHeaderProvider authorizationHeaderProvider
    ) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.authorizationHeaderProvider = authorizationHeaderProvider;
    }

    @Override
    public AtendimentoFaturamento buscar(Long atendimentoId) {
        try {
            AtendimentoClinicoResponse response = restClient.get()
                    .uri("/api/v1/atendimentos/{id}", atendimentoId)
                    .headers(headers -> {
                        String authorization = authorizationHeaderProvider.current();
                        if (authorization != null) {
                            headers.set(HttpHeaders.AUTHORIZATION, authorization);
                        }
                    })
                    .retrieve()
                    .body(AtendimentoClinicoResponse.class);

            if (response == null) {
                throw new BusinessException("Não foi possível consultar o atendimento " + atendimentoId);
            }

            return new AtendimentoFaturamento(
                    response.id(),
                    response.agendamentoId(),
                    response.status(),
                    response.valorTotal()
            );
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 404) {
                throw new ResourceNotFoundException("Atendimento não encontrado: " + atendimentoId);
            }
            if (status == 401 || status == 403) {
                throw new AccessDeniedException("Acesso negado pelo serviço clínico");
            }
            throw new BusinessException("Falha ao consultar o serviço clínico");
        } catch (ResourceAccessException exception) {
            throw new BusinessException("Serviço clínico indisponível");
        }
    }

    private record AtendimentoClinicoResponse(
            Long id,
            Long agendamentoId,
            String status,
            BigDecimal valorTotal
    ) {
    }
}
