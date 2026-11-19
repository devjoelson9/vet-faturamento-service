package br.com.vet.faturamento.application.service;

import br.com.vet.faturamento.application.dto.request.RegistrarPagamentoRequest;
import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ConflictException;
import br.com.vet.faturamento.application.gateway.AgendamentoGateway;
import br.com.vet.faturamento.application.gateway.AtendimentoFaturamento;
import br.com.vet.faturamento.application.gateway.AtendimentoGateway;
import br.com.vet.faturamento.domain.enums.FormaPagamento;
import br.com.vet.faturamento.domain.enums.StatusPagamento;
import br.com.vet.faturamento.domain.model.Pagamento;
import br.com.vet.faturamento.domain.repository.PagamentoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PagamentoServiceTest {

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private AtendimentoGateway atendimentoGateway;

    @Mock
    private AgendamentoGateway agendamentoGateway;

    @InjectMocks
    private PagamentoService service;

    @Test
    void registraPagamentoPagoEConcluiAgendamento() {
        LocalDateTime dataHora = LocalDateTime.of(2026, 11, 19, 10, 30);
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "FINALIZADO", new BigDecimal("150.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> {
            Pagamento pagamento = invocation.getArgument(0);
            pagamento.setId(10L);
            return pagamento;
        });

        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                null, dataHora, FormaPagamento.PIX, null));

        ArgumentCaptor<Pagamento> captor = ArgumentCaptor.forClass(Pagamento.class);
        verify(pagamentoRepository).save(captor.capture());
        Pagamento salvo = captor.getValue();

        assertThat(salvo.getAtendimentoId()).isEqualTo(1L);
        assertThat(salvo.getAgendamentoId()).isEqualTo(5L);
        assertThat(salvo.getValorTotal()).isEqualByComparingTo("150.00");
        assertThat(salvo.getDataHora()).isEqualTo(dataHora);
        assertThat(salvo.getFormaPagamento()).isEqualTo(FormaPagamento.PIX);
        assertThat(salvo.getStatus()).isEqualTo(StatusPagamento.PAGO);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(StatusPagamento.PAGO);
        verify(agendamentoGateway).concluir(5L);
    }

    @Test
    void aceitaValorInformadoIgualAoCalculado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "FINALIZADO", new BigDecimal("150.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                new BigDecimal("150.00"), null, FormaPagamento.DINHEIRO, null));

        assertThat(response.valorTotal()).isEqualByComparingTo("150.00");
    }

    @Test
    void recusaAtendimentoNaoFinalizado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "EM_ANDAMENTO", new BigDecimal("150.00")));

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("atendimentos realizados");

        verify(pagamentoRepository, never()).save(any());
        verify(agendamentoGateway, never()).concluir(any());
    }

    @Test
    void recusaValorDivergenteDoCalculado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "FINALIZADO", new BigDecimal("150.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                new BigDecimal("120.00"), null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("difere do valor calculado");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void recusaPagamentoDuplicado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "FINALIZADO", new BigDecimal("150.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("já possui pagamento");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void pagamentoPendenteNaoConcluiAgendamentoAteConfirmar() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "FINALIZADO", new BigDecimal("150.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> {
            Pagamento pagamento = invocation.getArgument(0);
            pagamento.setId(10L);
            return pagamento;
        });

        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.CARTAO_DEBITO, StatusPagamento.PENDENTE));

        assertThat(response.status()).isEqualTo(StatusPagamento.PENDENTE);
        verify(agendamentoGateway, never()).concluir(any());
    }
}
