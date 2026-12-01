package br.com.vet.faturamento.web.handler;

import br.com.vet.faturamento.application.dto.response.ApiErrorResponse;
import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ConflictException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
import br.com.vet.faturamento.application.dto.request.RegistrarPagamentoRequest;
import br.com.vet.faturamento.web.controller.PagamentoController;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private static final String PATH = "/api/v1/atendimentos/1/pagamentos";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);

    @Test
    void respondeBadRequestParaErroDeNegocio() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleBusiness(new BusinessException("O atendimento não possui valor total calculado"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(400);
        assertThat(response.getBody().error()).isEqualTo("Business Error");
        assertThat(response.getBody().message()).isEqualTo("O atendimento não possui valor total calculado");
        assertThat(response.getBody().path()).isEqualTo(PATH);
        assertThat(response.getBody().timestamp()).isNotNull();
    }

    @Test
    void respondeConflictParaPagamentoDuplicado() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleConflict(new ConflictException("O atendimento 1 já possui pagamento registrado"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().status()).isEqualTo(409);
        assertThat(response.getBody().message()).contains("já possui pagamento");
    }

    @Test
    void respondeNotFoundParaPagamentoInexistente() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleNotFound(new ResourceNotFoundException("Pagamento não encontrado: 30"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().message()).isEqualTo("Pagamento não encontrado: 30");
    }

    @Test
    void respondeForbiddenParaAcessoNegado() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleAccessDenied(new AccessDeniedException("negado"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().message()).isEqualTo("Acesso negado");
    }

    @Test
    void respondeConflictParaViolacaoDeIntegridade() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleDataIntegrity(new DataIntegrityViolationException("duplicado"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().message()).isEqualTo("Violação de integridade dos dados");
    }

    @Test
    void respondeInternalServerErrorParaErroInesperado() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleGeneric(new IllegalStateException("boom"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).isEqualTo("Erro interno do servidor");
    }

    @Test
    void juntaMensagensDosCamposInvalidos() throws Exception {
        Method method = PagamentoController.class.getDeclaredMethod(
                "registrar", Long.class, RegistrarPagamentoRequest.class);
        BeanPropertyBindingResult bindingResult =
                new BeanPropertyBindingResult(new Object(), "registrarPagamentoRequest");
        bindingResult.addError(new FieldError(
                "registrarPagamentoRequest", "formaPagamento", "Forma de pagamento é obrigatória"));
        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(new MethodParameter(method, 1), bindingResult);

        ResponseEntity<ApiErrorResponse> response = handler.handleValidation(exception, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error()).isEqualTo("Validation Error");
        assertThat(response.getBody().message()).isEqualTo("Forma de pagamento é obrigatória");
    }
}
