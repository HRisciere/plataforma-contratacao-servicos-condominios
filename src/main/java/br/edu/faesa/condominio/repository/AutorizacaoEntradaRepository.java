package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AutorizacaoEntradaRepository extends JpaRepository<AutorizacaoEntrada, Long> {
    Optional<AutorizacaoEntrada> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigo(String codigo);

    Optional<AutorizacaoEntrada> findFirstBySolicitacaoOrderByIdDesc(Solicitacao solicitacao);

    List<AutorizacaoEntrada> findBySolicitacaoAndSituacaoIn(Solicitacao solicitacao,
                                                            Collection<SituacaoAutorizacao> situacoes);

    /** Autorizações ativas cujo período inclui o dia informado (portaria e painel do síndico). */
    @Query("select a from AutorizacaoEntrada a where a.solicitacao.unidade.bloco.condominio = ?1"
            + " and a.situacao = ?2 and ?3 between a.dataInicio and a.dataFim order by a.horaInicio, a.codigo")
    List<AutorizacaoEntrada> listarVigentes(Condominio condominio, SituacaoAutorizacao situacao, LocalDate dia);

    /** RN04: autorizações ainda não usadas de um prestador, canceladas quando ele é bloqueado. */
    @Query("select a from AutorizacaoEntrada a where a.solicitacao.prestador = ?1 and a.situacao in ?2"
            + " and a.dataFim >= ?3")
    List<AutorizacaoEntrada> listarFuturasDoPrestador(Prestador prestador, Collection<SituacaoAutorizacao> situacoes,
                                                       LocalDate hoje);
}