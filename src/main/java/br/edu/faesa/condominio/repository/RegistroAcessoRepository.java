package br.edu.faesa.condominio.repository;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.RegistroAcesso;
import br.edu.faesa.condominio.domain.Solicitacao;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RegistroAcessoRepository extends JpaRepository<RegistroAcesso, Long> {
    Optional<RegistroAcesso> findFirstByAutorizacaoOrderByDataHoraDescIdDesc(AutorizacaoEntrada autorizacao);

    List<RegistroAcesso> findByAutorizacaoOrderByDataHora(AutorizacaoEntrada autorizacao);

    boolean existsByAutorizacaoSolicitacaoAndTipo(Solicitacao solicitacao, TipoRegistro tipo);

    @Query("select r from RegistroAcesso r where r.autorizacao.solicitacao.unidade.bloco.condominio = ?1"
            + " order by r.dataHora desc, r.id desc")
    List<RegistroAcesso> ultimos(Condominio condominio, Limit limite);

    @Query("select r from RegistroAcesso r where r.autorizacao.solicitacao.unidade.bloco.condominio = ?1"
            + " and r.dataHora >= ?2 and r.dataHora < ?3 order by r.dataHora desc, r.id desc")
    List<RegistroAcesso> listarPorPeriodo(Condominio condominio, LocalDateTime inicio, LocalDateTime fim);
}