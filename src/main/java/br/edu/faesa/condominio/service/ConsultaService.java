package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Avaliacao;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Pagamento;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.AvaliacaoRepository;
import br.edu.faesa.condominio.repository.PagamentoRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Monta as informações exibidas nas listas de solicitações (somente leitura). */
@Service
@Transactional(readOnly = true)
public class ConsultaService {

    private final SolicitacaoRepository solicitacoes;
    private final AutorizacaoEntradaRepository autorizacoes;
    private final PagamentoRepository pagamentos;
    private final AvaliacaoRepository avaliacoes;
    private final Clock clock;

    public ConsultaService(SolicitacaoRepository solicitacoes, AutorizacaoEntradaRepository autorizacoes,
                           PagamentoRepository pagamentos, AvaliacaoRepository avaliacoes, Clock clock) {
        this.solicitacoes = solicitacoes;
        this.autorizacoes = autorizacoes;
        this.pagamentos = pagamentos;
        this.avaliacoes = avaliacoes;
        this.clock = clock;
    }

    /** Solicitação com a autorização atual, o pagamento e a avaliação, quando existirem. */
    public record Item(Solicitacao solicitacao, AutorizacaoEntrada autorizacao, Pagamento pagamento,
                       Avaliacao avaliacao, boolean emGarantia) {
        public Solicitacao getS() {
            return solicitacao;
        }
    }

    public Item item(Solicitacao s) {
        return new Item(s,
                autorizacoes.findFirstBySolicitacaoOrderByIdDesc(s).orElse(null),
                pagamentos.findBySolicitacao(s).orElse(null),
                avaliacoes.findBySolicitacao(s).orElse(null),
                s.getStatus() == StatusSolicitacao.FINALIZADA && s.emGarantia(LocalDate.now(clock)));
    }

    /** RF09: solicitações do morador, com filtro "andamento" ou "finalizadas". */
    public List<Item> doMorador(Usuario morador, String filtro) {
        return solicitacoes.findByMoradorOrderByIdDesc(morador).stream()
                .filter(s -> switch (filtro == null ? "" : filtro) {
                    case "andamento" -> s.getStatus().emAndamento();
                    case "finalizadas" -> !s.getStatus().emAndamento();
                    default -> true;
                })
                .map(this::item).toList();
    }

    /** RF22: histórico de manutenções da unidade (serviços concluídos e finalizados). */
    public List<Item> historicoDaUnidade(Unidade unidade) {
        return solicitacoes.findByUnidadeOrderByIdDesc(unidade).stream()
                .filter(s -> s.getStatus() == StatusSolicitacao.FINALIZADA || s.getStatus() == StatusSolicitacao.CONCLUIDA)
                .map(this::item).toList();
    }

    public List<Item> doPrestador(Prestador p, Collection<StatusSolicitacao> status, boolean recentesPrimeiro) {
        List<Solicitacao> lista = recentesPrimeiro
                ? solicitacoes.findByPrestadorAndStatusInOrderByIdDesc(p, status)
                : solicitacoes.findByPrestadorAndStatusInOrderByDataDesejadaAscIdAsc(p, status);
        return lista.stream().map(this::item).toList();
    }

    public List<Item> doCondominio(Condominio c, Collection<StatusSolicitacao> status) {
        List<Solicitacao> lista = status == null || status.isEmpty()
                ? solicitacoes.listarDoCondominio(c)
                : solicitacoes.listarDoCondominioPorStatus(c, status);
        return lista.stream().map(this::item).toList();
    }

    public List<Solicitacao> pendentes(Condominio c) {
        return solicitacoes.listarDoCondominioPorStatus(c, StatusSolicitacao.PENDENTE);
    }
}
