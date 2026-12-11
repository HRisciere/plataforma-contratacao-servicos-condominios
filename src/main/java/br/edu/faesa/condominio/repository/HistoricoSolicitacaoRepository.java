package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.HistoricoSolicitacao;
import br.edu.faesa.condominio.domain.Solicitacao;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoSolicitacaoRepository extends JpaRepository<HistoricoSolicitacao, Long> {
    List<HistoricoSolicitacao> findBySolicitacaoOrderByDataHoraAscIdAsc(Solicitacao solicitacao);
}