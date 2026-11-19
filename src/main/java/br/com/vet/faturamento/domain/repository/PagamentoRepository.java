package br.com.vet.faturamento.domain.repository;

import br.com.vet.faturamento.domain.model.Pagamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {

    List<Pagamento> findByAtendimentoIdAndDeletadoEmIsNullOrderByDataHoraAsc(Long atendimentoId);

    Optional<Pagamento> findByIdAndAtendimentoIdAndDeletadoEmIsNull(Long id, Long atendimentoId);

    boolean existsByAtendimentoIdAndDeletadoEmIsNull(Long atendimentoId);
}
