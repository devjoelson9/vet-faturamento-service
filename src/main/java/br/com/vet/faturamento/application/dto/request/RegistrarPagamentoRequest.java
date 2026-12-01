package br.com.vet.faturamento.application.dto.request;

import br.com.vet.faturamento.domain.enums.FormaPagamento;
import br.com.vet.faturamento.domain.enums.StatusPagamento;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * RF19 — dados informados pela recepcionista ao registrar o pagamento.
 *
 * <p>{@code valorTotal} é opcional e serve apenas para conferência: o valor
 * oficial é o calculado pelo serviço clínico (RN13). Quando informado e
 * diferente do calculado, o registro é recusado.</p>
 */
public record RegistrarPagamentoRequest(

        @DecimalMin(value = "0.01", message = "Valor deve ser maior que zero")
        @Digits(integer = 8, fraction = 2,
                message = "Valor deve ter no máximo 8 dígitos inteiros e 2 decimais")
        BigDecimal valorTotal,

        LocalDateTime dataHora,

        @NotNull(message = "Forma de pagamento é obrigatória")
        FormaPagamento formaPagamento,

        StatusPagamento status

) {
}
