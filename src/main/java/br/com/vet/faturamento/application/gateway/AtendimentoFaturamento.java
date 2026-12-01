package br.com.vet.faturamento.application.gateway;

import java.math.BigDecimal;

/**
 * Dados do atendimento necessários ao faturamento. O atendimento é mantido
 * pelo serviço clínico; o faturamento apenas consulta (fonte da verdade).
 */
public record AtendimentoFaturamento(
        Long id,
        Long agendamentoId,
        String status,
        BigDecimal valorTotal
) {
}
