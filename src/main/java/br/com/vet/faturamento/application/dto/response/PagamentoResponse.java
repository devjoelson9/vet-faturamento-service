package br.com.vet.faturamento.application.dto.response;

import br.com.vet.faturamento.domain.enums.FormaPagamento;
import br.com.vet.faturamento.domain.enums.StatusPagamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagamentoResponse(
        Long id,
        Long atendimentoId,
        Long agendamentoId,
        BigDecimal valorTotal,
        LocalDateTime dataHora,
        StatusPagamento status,
        FormaPagamento formaPagamento,
        LocalDateTime criadoEm,
        LocalDateTime atualizadoEm
) {
}
