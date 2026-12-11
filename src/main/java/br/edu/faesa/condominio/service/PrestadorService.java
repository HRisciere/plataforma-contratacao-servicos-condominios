package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta de prestadores aptos (RF07) e bloqueio pelo síndico (RF21, RN04). */
@Service
@Transactional
public class PrestadorService {

    private static final Set<StatusSolicitacao> AINDA_NAO_INICIADAS = EnumSet.of(StatusSolicitacao.PENDENTE,
            StatusSolicitacao.APROVADA, StatusSolicitacao.ACEITA);

    private final PrestadorRepository prestadores;
    private final SolicitacaoRepository solicitacoes;
    private final AutorizacaoEntradaRepository autorizacoes;
    private final SolicitacaoService solicitacaoService;
    private final NotificacaoService notificacoes;
    private final Clock clock;

    public PrestadorService(PrestadorRepository prestadores, SolicitacaoRepository solicitacoes,
                            AutorizacaoEntradaRepository autorizacoes, SolicitacaoService solicitacaoService,
                            NotificacaoService notificacoes, Clock clock) {
        this.prestadores = prestadores;
        this.solicitacoes = solicitacoes;
        this.autorizacoes = autorizacoes;
        this.solicitacaoService = solicitacaoService;
        this.notificacoes = notificacoes;
        this.clock = clock;
    }

    /**
     * RF07, RN02 a RN04: prestadores aptos da categoria. Os mais bem avaliados aparecem primeiro e os
     * novos (menos de três avaliações) depois, identificados com o selo "Novo".
     */
    @Transactional(readOnly = true)
    public List<Prestador> aptos(Condominio condominio, Categoria categoria) {
        return prestadores.listarDoCondominio(condominio).stream()
                .filter(Prestador::estaApto)
                .filter(p -> p.atende(categoria))
                .sorted(Comparator.comparing(Prestador::isNovo)
                        .thenComparing(p -> p.getMediaAvaliacao() == null ? BigDecimal.ZERO : p.getMediaAvaliacao(),
                                Comparator.reverseOrder()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Prestador> doCondominio(Condominio condominio) {
        return prestadores.listarDoCondominio(condominio);
    }

    @Transactional(readOnly = true)
    public Prestador buscar(Long id) {
        return prestadores.findById(id).orElseThrow(() -> new RegraNegocioException("Prestador não encontrado."));
    }

    /**
     * RN04: o prestador bloqueado sai das buscas, não recebe solicitações e tem as autorizações futuras
     * canceladas. Pedidos ainda não iniciados voltam ao morador para que ele indique outro prestador.
     */
    public void bloquear(Long prestadorId, String motivo, Usuario sindico) {
        Prestador p = doSindico(prestadorId, sindico);
        if (motivo == null || motivo.isBlank()) {
            throw new RegraNegocioException("Informe o motivo do bloqueio.");
        }
        p.setBloqueado(true);
        p.setMotivoBloqueio(motivo.trim());
        LocalDate hoje = LocalDate.now(clock);
        for (AutorizacaoEntrada a : autorizacoes.listarFuturasDoPrestador(p,
                EnumSet.of(SituacaoAutorizacao.AGUARDANDO_ACEITE, SituacaoAutorizacao.ATIVA), hoje)) {
            if (a.getSolicitacao().getStatus() != StatusSolicitacao.EM_EXECUCAO) {
                a.setSituacao(SituacaoAutorizacao.CANCELADA);
            }
        }
        for (Solicitacao s : solicitacoes.findByPrestadorAndStatusInOrderByIdDesc(p, AINDA_NAO_INICIADAS)) {
            s.setJustificativaRecusa("Prestador indisponível: bloqueado pelo síndico.");
            solicitacaoService.mudarStatus(s, StatusSolicitacao.RECUSADA_PRESTADOR, sindico);
            notificacoes.notificar(s.getMorador(), s, "O prestador da solicitação #" + s.getId()
                    + " ficou indisponível. Indique outro prestador.");
        }
        notificacoes.notificar(p.getUsuario(), null, "Seu cadastro foi bloqueado pelo síndico. Motivo: " + motivo.trim());
    }

    public void desbloquear(Long prestadorId, Usuario sindico) {
        Prestador p = doSindico(prestadorId, sindico);
        p.setBloqueado(false);
        p.setMotivoBloqueio(null);
        notificacoes.notificar(p.getUsuario(), null, "Seu cadastro foi desbloqueado pelo síndico.");
    }

    private Prestador doSindico(Long prestadorId, Usuario sindico) {
        Prestador p = buscar(prestadorId);
        if (!p.getUsuario().getCondominio().getId().equals(sindico.getCondominio().getId())) {
            throw new RegraNegocioException("Prestador não encontrado.");
        }
        return p;
    }
}
