package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Pagamento;
import br.edu.faesa.condominio.domain.Solicitacao;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {
    Optional<Pagamento> findBySolicitacao(Solicitacao solicitacao);

    @Query("select count(p) from Pagamento p where p.solicitacao.unidade.bloco.condominio = ?1"
            + " and p.registradoEm >= ?2 and p.registradoEm < ?3")
    long contarNoPeriodo(Condominio condominio, LocalDateTime inicio, LocalDateTime fim);
}