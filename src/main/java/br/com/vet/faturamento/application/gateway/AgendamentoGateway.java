package br.com.vet.faturamento.application.gateway;

public interface AgendamentoGateway {

    /**
     * Finaliza o agendamento vinculado ao atendimento pago, levando-o para
     * CONCLUIDO (RF20/RN14). A transição é idempotente.
     */
    void concluir(Long agendamentoId);
}
