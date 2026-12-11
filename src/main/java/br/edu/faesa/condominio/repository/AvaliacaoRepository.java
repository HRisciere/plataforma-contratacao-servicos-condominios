package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Avaliacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {
    Optional<Avaliacao> findBySolicitacao(Solicitacao solicitacao);

    boolean existsBySolicitacao(Solicitacao solicitacao);

    List<Avaliacao> findBySolicitacaoPrestadorOrderByCriadaEmDesc(Prestador prestador);
}