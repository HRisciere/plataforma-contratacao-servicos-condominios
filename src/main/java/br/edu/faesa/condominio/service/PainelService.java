package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.repository.PagamentoRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF24: indicadores do painel do síndico. */
@Service
@Transactional(readOnly = true)
public class PainelService {

    private final SolicitacaoRepository solicitacoes;
    private final PrestadorRepository prestadores;
    private final PagamentoRepository pagamentos;
    private final AcessoService acessos;
    private final Clock clock;

    public PainelService(SolicitacaoRepository solicitacoes, PrestadorRepository prestadores,
                         PagamentoRepository pagamentos, AcessoService acessos, Clock clock) {
        this.solicitacoes = solicitacoes;
        this.prestadores = prestadores;
        this.pagamentos = pagamentos;
        this.acessos = acessos;
        this.clock = clock;
    }

    public record Indicadores(long pendentes, long autorizacoesHoje, long prestadoresAptos, long finalizadosNoMes) {
    }

    public Indicadores indicadores(Condominio c) {
        LocalDate hoje = LocalDate.now(clock);
        LocalDate inicioMes = hoje.withDayOfMonth(1);
        return new Indicadores(
                solicitacoes.listarDoCondominioPorStatus(c, StatusSolicitacao.PENDENTE).size(),
                acessos.vigentesHoje(c).size(),
                prestadores.listarDoCondominio(c).stream().filter(Prestador::estaApto).count(),
                pagamentos.contarNoPeriodo(c, inicioMes.atStartOfDay(), inicioMes.plusMonths(1).atStartOfDay()));
    }
}
