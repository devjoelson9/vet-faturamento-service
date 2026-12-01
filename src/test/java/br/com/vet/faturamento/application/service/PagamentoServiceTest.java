package br.com.vet.faturamento.application.service;

import br.com.vet.faturamento.application.dto.request.RegistrarPagamentoRequest;
import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ConflictException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PagamentoServiceTest {

    private static final BigDecimal VALOR_CALCULADO = new BigDecimal("150.00");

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
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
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
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                new BigDecimal("150.00"), null, FormaPagamento.DINHEIRO, null));

        assertThat(response.valorTotal()).isEqualByComparingTo("150.00");
    }

    @Test
    void recusaAtendimentoNaoFinalizado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(
                new AtendimentoFaturamento(1L, 5L, "EM_ANDAMENTO", VALOR_CALCULADO));

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("atendimentos realizados");

        verify(pagamentoRepository, never()).save(any());
        verify(agendamentoGateway, never()).concluir(any());
    }

    @Test
    void recusaValorDivergenteDoCalculado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                new BigDecimal("120.00"), null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("difere do valor calculado");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void recusaPagamentoDuplicado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("já possui pagamento");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void pagamentoPendenteNaoConcluiAgendamentoAteConfirmar() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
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

    @Test
    void recusaAtendimentoSemValorCalculado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, null));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("não possui valor total calculado");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void recusaAtendimentoComValorCalculadoZerado() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, new BigDecimal("0.00")));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("não possui valor total calculado");

        verify(pagamentoRepository, never()).save(any());
    }

    @Test
    void usaDataHoraAtualQuandoNaoInformada() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(5L, VALOR_CALCULADO));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime antes = LocalDateTime.now();
        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null));
        LocalDateTime depois = LocalDateTime.now();

        assertThat(response.dataHora()).isBetween(antes, depois);
    }

    @Test
    void naoConcluiAgendamentoQuandoPagamentoNaoTemAgendamento() {
        when(atendimentoGateway.buscar(1L)).thenReturn(atendimentoFinalizado(null, VALOR_CALCULADO));
        when(pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(1L)).thenReturn(false);
        when(pagamentoRepository.save(any(Pagamento.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.registrar(1L, new RegistrarPagamentoRequest(
                null, null, FormaPagamento.PIX, null));

        assertThat(response.agendamentoId()).isNull();
        assertThat(response.status()).isEqualTo(StatusPagamento.PAGO);
        verifyNoInteractions(agendamentoGateway);
    }

    @Test
    void listarMapeiaPagamentosDoAtendimento() {
        Pagamento primeiro = pagamento(20L, 1L, 5L, StatusPagamento.PAGO,
                LocalDateTime.of(2026, 11, 19, 9, 0));
        Pagamento segundo = pagamento(21L, 1L, 5L, StatusPagamento.PENDENTE,
                LocalDateTime.of(2026, 11, 19, 10, 0));
        when(pagamentoRepository.findByAtendimentoIdAndDeletadoEmIsNullOrderByDataHoraAsc(1L))
                .thenReturn(List.of(primeiro, segundo));

        var response = service.listar(1L);

        assertThat(response).hasSize(2);
        assertThat(response.get(0).id()).isEqualTo(20L);
        assertThat(response.get(0).status()).isEqualTo(StatusPagamento.PAGO);
        assertThat(response.get(1).id()).isEqualTo(21L);
        assertThat(response.get(1).dataHora()).isEqualTo(LocalDateTime.of(2026, 11, 19, 10, 0));
    }

    @Test
    void listarRetornaVazioQuandoNaoHaPagamentos() {
        when(pagamentoRepository.findByAtendimentoIdAndDeletadoEmIsNullOrderByDataHoraAsc(99L))
                .thenReturn(List.of());

        assertThat(service.listar(99L)).isEmpty();
        verifyNoInteractions(agendamentoGateway);
    }

    @Test
    void confirmarPagamentoPendenteConcluiAgendamento() {
        Pagamento pendente = pagamento(30L, 1L, 5L, StatusPagamento.PENDENTE,
                LocalDateTime.of(2026, 11, 19, 8, 0));
        when(pagamentoRepository.findByIdAndAtendimentoIdAndDeletadoEmIsNull(30L, 1L))
                .thenReturn(Optional.of(pendente));
        when(pagamentoRepository.save(pendente)).thenReturn(pendente);

        var response = service.confirmar(1L, 30L);

        assertThat(pendente.getStatus()).isEqualTo(StatusPagamento.PAGO);
        assertThat(response.status()).isEqualTo(StatusPagamento.PAGO);
        verify(pagamentoRepository).save(pendente);
        verify(agendamentoGateway).concluir(5L);
    }

    @Test
    void confirmarPreencheDataHoraQuandoAusente() {
        Pagamento pendente = pagamento(30L, 1L, 5L, StatusPagamento.PENDENTE, null);
        when(pagamentoRepository.findByIdAndAtendimentoIdAndDeletadoEmIsNull(30L, 1L))
                .thenReturn(Optional.of(pendente));
        when(pagamentoRepository.save(pendente)).thenReturn(pendente);

        var response = service.confirmar(1L, 30L);

        assertThat(response.dataHora()).isNotNull();
        assertThat(response.status()).isEqualTo(StatusPagamento.PAGO);
    }

    @Test
    void confirmarPagamentoJaPagoNaoAlteraNemConclui() {
        Pagamento pago = pagamento(30L, 1L, 5L, StatusPagamento.PAGO,
                LocalDateTime.of(2026, 11, 19, 8, 0));
        when(pagamentoRepository.findByIdAndAtendimentoIdAndDeletadoEmIsNull(30L, 1L))
                .thenReturn(Optional.of(pago));

        var response = service.confirmar(1L, 30L);

        assertThat(response.status()).isEqualTo(StatusPagamento.PAGO);
        verify(pagamentoRepository, never()).save(any());
        verifyNoInteractions(agendamentoGateway);
    }

    @Test
    void confirmarLancaNotFoundQuandoPagamentoNaoExiste() {
        when(pagamentoRepository.findByIdAndAtendimentoIdAndDeletadoEmIsNull(30L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmar(1L, 30L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Pagamento não encontrado");

        verify(pagamentoRepository, never()).save(any());
        verifyNoInteractions(agendamentoGateway);
    }

    private AtendimentoFaturamento atendimentoFinalizado(Long agendamentoId, BigDecimal valorTotal) {
        return new AtendimentoFaturamento(1L, agendamentoId, "FINALIZADO", valorTotal);
    }

    private Pagamento pagamento(
            Long id,
            Long atendimentoId,
            Long agendamentoId,
            StatusPagamento status,
            LocalDateTime dataHora
    ) {
        Pagamento pagamento = new Pagamento();
        pagamento.setId(id);
        pagamento.setAtendimentoId(atendimentoId);
        pagamento.setAgendamentoId(agendamentoId);
        pagamento.setValorTotal(VALOR_CALCULADO);
        pagamento.setDataHora(dataHora);
        pagamento.setFormaPagamento(FormaPagamento.PIX);
        pagamento.setStatus(status);
        return pagamento;
    }
}
