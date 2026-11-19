package br.com.vet.faturamento.application.service;

import br.com.vet.faturamento.application.dto.request.RegistrarPagamentoRequest;
import br.com.vet.faturamento.application.dto.response.PagamentoResponse;
import br.com.vet.faturamento.application.exception.BusinessException;
import br.com.vet.faturamento.application.exception.ConflictException;
import br.com.vet.faturamento.application.exception.ResourceNotFoundException;
import br.com.vet.faturamento.application.gateway.AgendamentoGateway;
import br.com.vet.faturamento.application.gateway.AtendimentoFaturamento;
import br.com.vet.faturamento.application.gateway.AtendimentoGateway;
import br.com.vet.faturamento.domain.enums.StatusPagamento;
import br.com.vet.faturamento.domain.model.Pagamento;
import br.com.vet.faturamento.domain.repository.PagamentoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PagamentoService {

    private static final String STATUS_ATENDIMENTO_REALIZADO = "FINALIZADO";
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final PagamentoRepository pagamentoRepository;
    private final AtendimentoGateway atendimentoGateway;
    private final AgendamentoGateway agendamentoGateway;

    /**
     * RF19 + RN14 — registra o pagamento somente para atendimento realizado.
     * O valor é o calculado pelo serviço clínico (RN13). Quando o pagamento é
     * registrado como PAGO, o agendamento é concluído automaticamente (RF20).
     */
    @Transactional
    public PagamentoResponse registrar(Long atendimentoId, RegistrarPagamentoRequest request) {
        AtendimentoFaturamento atendimento = atendimentoGateway.buscar(atendimentoId);

        if (!STATUS_ATENDIMENTO_REALIZADO.equals(atendimento.status())) {
            throw new BusinessException(
                    "O pagamento só pode ser registrado em atendimentos realizados (status FINALIZADO)");
        }

        if (pagamentoRepository.existsByAtendimentoIdAndDeletadoEmIsNull(atendimentoId)) {
            throw new ConflictException(
                    "O atendimento " + atendimentoId + " já possui pagamento registrado");
        }

        BigDecimal valorTotal = validarValor(atendimento, request.valorTotal());

        Pagamento pagamento = new Pagamento();
        pagamento.setAtendimentoId(atendimentoId);
        pagamento.setAgendamentoId(atendimento.agendamentoId());
        pagamento.setValorTotal(valorTotal);
        pagamento.setDataHora(request.dataHora() != null ? request.dataHora() : LocalDateTime.now());
        pagamento.setFormaPagamento(request.formaPagamento());
        pagamento.setStatus(request.status() != null ? request.status() : StatusPagamento.PAGO);

        Pagamento salvo = pagamentoRepository.save(pagamento);
        concluirAgendamentoSePago(salvo);

        return toResponse(salvo);
    }

    @Transactional(readOnly = true)
    public List<PagamentoResponse> listar(Long atendimentoId) {
        return pagamentoRepository
                .findByAtendimentoIdAndDeletadoEmIsNullOrderByDataHoraAsc(atendimentoId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Confirma um pagamento registrado como pendente e, com isso, finaliza o
     * faturamento do atendimento (RF20).
     */
    @Transactional
    public PagamentoResponse confirmar(Long atendimentoId, Long pagamentoId) {
        Pagamento pagamento = pagamentoRepository
                .findByIdAndAtendimentoIdAndDeletadoEmIsNull(pagamentoId, atendimentoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Pagamento não encontrado: " + pagamentoId));

        if (pagamento.getStatus() == StatusPagamento.PAGO) {
            return toResponse(pagamento);
        }

        pagamento.setStatus(StatusPagamento.PAGO);
        if (pagamento.getDataHora() == null) {
            pagamento.setDataHora(LocalDateTime.now());
        }

        Pagamento salvo = pagamentoRepository.save(pagamento);
        concluirAgendamentoSePago(salvo);

        return toResponse(salvo);
    }

    /**
     * RN13 — o valor final é o total calculado pelo serviço clínico (valor base
     * + procedimentos + medicamentos). O valor informado, quando presente, é
     * apenas conferido.
     */
    private BigDecimal validarValor(AtendimentoFaturamento atendimento, BigDecimal valorInformado) {
        BigDecimal valorCalculado = atendimento.valorTotal();

        if (valorCalculado == null || valorCalculado.compareTo(ZERO) <= 0) {
            throw new BusinessException("O atendimento não possui valor total calculado");
        }

        if (valorInformado != null && valorInformado.compareTo(valorCalculado) != 0) {
            throw new BusinessException(
                    "O valor informado (" + valorInformado + ") difere do valor calculado ("
                            + valorCalculado + ")");
        }

        return valorCalculado;
    }

    private void concluirAgendamentoSePago(Pagamento pagamento) {
        if (pagamento.getStatus() != StatusPagamento.PAGO) {
            return;
        }

        if (pagamento.getAgendamentoId() == null) {
            log.warn("Pagamento {} registrado sem agendamento vinculado", pagamento.getId());
            return;
        }

        agendamentoGateway.concluir(pagamento.getAgendamentoId());
    }

    private PagamentoResponse toResponse(Pagamento pagamento) {
        return new PagamentoResponse(
                pagamento.getId(),
                pagamento.getAtendimentoId(),
                pagamento.getAgendamentoId(),
                pagamento.getValorTotal(),
                pagamento.getDataHora(),
                pagamento.getStatus(),
                pagamento.getFormaPagamento(),
                pagamento.getCriadoEm(),
                pagamento.getAtualizadoEm()
        );
    }
}
