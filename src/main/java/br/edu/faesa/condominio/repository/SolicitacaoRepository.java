package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SolicitacaoRepository extends JpaRepository<Solicitacao, Long> {
    List<Solicitacao> findByMoradorOrderByIdDesc(Usuario morador);

    List<Solicitacao> findByUnidadeOrderByIdDesc(Unidade unidade);

    List<Solicitacao> findByPrestadorAndStatusInOrderByDataDesejadaAscIdAsc(Prestador prestador,
                                                                            Collection<StatusSolicitacao> status);

    List<Solicitacao> findByPrestadorAndStatusInOrderByIdDesc(Prestador prestador, Collection<StatusSolicitacao> status);

    @Query("select s from Solicitacao s where s.unidade.bloco.condominio = ?1 order by s.id desc")
    List<Solicitacao> listarDoCondominio(Condominio condominio);

    @Query("select s from Solicitacao s where s.unidade.bloco.condominio = ?1 and s.status = ?2 order by s.id")
    List<Solicitacao> listarDoCondominioPorStatus(Condominio condominio, StatusSolicitacao status);

    @Query("select s from Solicitacao s where s.unidade.bloco.condominio = ?1 and s.status in ?2 order by s.id desc")
    List<Solicitacao> listarDoCondominioPorStatus(Condominio condominio, Collection<StatusSolicitacao> status);
}