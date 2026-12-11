package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Avaliacao;
import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.FormaPagamento;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.Periodo;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.HistoricoSolicitacao;
import br.edu.faesa.condominio.domain.Pagamento;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.AvaliacaoRepository;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.HistoricoSolicitacaoRepository;
import br.edu.faesa.condominio.repository.PagamentoRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.RegistroAcessoRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ciclo de vida da solicitação de serviço (RF08 a RF20) e as regras de negócio que o condicionam.
 * Cada mudança de situação é gravada no histórico (RNF04) e notificada aos envolvidos (RF15).
 */
@Service
@Transactional
public class SolicitacaoService {

    private static final String LETRAS_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Set<StatusSolicitacao> CANCELAVEIS = EnumSet.of(StatusSolicitacao.PENDENTE,
            StatusSolicitacao.APROVADA, StatusSolicitacao.ACEITA, StatusSolicitacao.RECUSADA_PRESTADOR);
    private static final Set<SituacaoAutorizacao> NAO_ENCERRADAS = EnumSet.of(SituacaoAutorizacao.AGUARDANDO_ACEITE,
            SituacaoAutorizacao.ATIVA);

    private final SolicitacaoRepository solicitacoes;
    private final PrestadorRepository prestadores;
    private final CategoriaRepository categorias;
    private final AutorizacaoEntradaRepository autorizacoes;
    private final RegistroAcessoRepository registros;
    private final PagamentoRepository pagamentos;
    private final AvaliacaoRepository avaliacoes;
    private final HistoricoSolicitacaoRepository historico;
    private final NotificacaoService notificacoes;
    private final Clock clock;
    private final String prefixoCodigo;
    private final SecureRandom random = new SecureRandom();

    public SolicitacaoService(SolicitacaoRepository solicitacoes, PrestadorRepository prestadores,
                              CategoriaRepository categorias, AutorizacaoEntradaRepository autorizacoes,
                              RegistroAcessoRepository registros, PagamentoRepository pagamentos,
                              AvaliacaoRepository avaliacoes, HistoricoSolicitacaoRepository historico,
                              NotificacaoService notificacoes, Clock clock,
                              @Value("${app.codigo-prefixo:PF}") String prefixoCodigo) {
        this.solicitacoes = solicitacoes;
        this.prestadores = prestadores;
        this.categorias = categorias;
        this.autorizacoes = autorizacoes;
        this.registros = registros;
        this.pagamentos = pagamentos;
        this.avaliacoes = avaliacoes;
        this.historico = historico;
        this.notificacoes = notificacoes;
        this.clock = clock;
        this.prefixoCodigo = prefixoCodigo;
    }

    // ---------------------------------------------------------------- morador

    /** RF08: o morador registra a solicitação para a própria unidade (RN11) com um prestador apto (RN02, RN03). */
    public Solicitacao criar(Usuario morador, Long categoriaId, Long prestadorId, String descricao,
                             LocalDate dataDesejada, Periodo periodo) {
        if (morador.getUnidade() == null) {
            throw new RegraNegocioException("Seu cadastro não está vinculado a uma unidade.");
        }
        Categoria categoria = categoriaAtiva(categoriaId);
        Prestador prestador = prestadorApto(prestadorId, categoria);
        if (descricao == null || descricao.isBlank()) {
            throw new RegraNegocioException("Descreva o problema.");
        }
        validarDataDesejada(morador.getCondominio(), dataDesejada);
        if (periodo == null) {
            throw new RegraNegocioException("Escolha o período desejado.");
        }
        Solicitacao s = new Solicitacao();
        s.setMorador(morador);
        s.setUnidade(morador.getUnidade());
        s.setCategoria(categoria);
        s.setPrestador(prestador);
        s.setDescricao(descricao.trim());
        s.setDataDesejada(dataDesejada);
        s.setPeriodo(periodo);
        s.setStatus(StatusSolicitacao.PENDENTE);
        s.setCriadaEm(agora());
        solicitacoes.save(s);
        registrarHistorico(s, morador, null);
        notificacoes.notificarPerfil(morador.getCondominio(), Perfil.SINDICO, s,
                "Nova solicitação #" + s.getId() + " de " + morador.getNome() + " (" + s.getUnidade().getRotulo()
                        + "), " + categoria.getNome() + ", aguardando análise.");
        return s;
    }

    /** RF10 e RN10: o morador só cancela antes da primeira entrada do prestador. */
    public void cancelar(Long id, Usuario morador) {
        Solicitacao s = doMorador(id, morador);
        if (!CANCELAVEIS.contains(s.getStatus())
                || registros.existsByAutorizacaoSolicitacaoAndTipo(s, TipoRegistro.ENTRADA)) {
            throw new RegraNegocioException("A solicitação só pode ser cancelada antes da entrada do prestador.");
        }
        boolean prestadorJaSabia = s.getStatus() == StatusSolicitacao.APROVADA
                || s.getStatus() == StatusSolicitacao.ACEITA;
        cancelarAutorizacoes(s);
        mudarStatus(s, StatusSolicitacao.CANCELADA, morador);
        notificacoes.notificarPerfil(s.getUnidade().getBloco().getCondominio(), Perfil.SINDICO, s,
                "A solicitação #" + s.getId() + " foi cancelada pelo morador.");
        if (prestadorJaSabia) {
            notificacoes.notificar(s.getPrestador().getUsuario(), s,
                    "A solicitação #" + s.getId() + " foi cancelada pelo morador.");
        }
    }

    /** RN09: depois da recusa do prestador, o morador indica outro, e a solicitação volta ao síndico. */
    public void indicarOutroPrestador(Long id, Usuario morador, Long prestadorId) {
        Solicitacao s = doMorador(id, morador);
        if (s.getStatus() != StatusSolicitacao.RECUSADA_PRESTADOR) {
            throw new RegraNegocioException("Só é possível trocar o prestador depois de uma recusa.");
        }
        Prestador novo = prestadorApto(prestadorId, s.getCategoria());
        s.setPrestador(novo);
        s.setJustificativaRecusa(null);
        mudarStatus(s, StatusSolicitacao.PENDENTE, morador);
        notificacoes.notificarPerfil(morador.getCondominio(), Perfil.SINDICO, s,
                "A solicitação #" + s.getId() + " recebeu um novo prestador (" + novo.getNomeExibicao()
                        + ") e aguarda nova análise.");
    }

    /** RF19 e RN13: o morador confirma a conclusão e registra o pagamento feito ao prestador. */
    public void confirmarConclusao(Long id, Usuario morador, FormaPagamento forma, BigDecimal valor) {
        Solicitacao s = doMorador(id, morador);
        exigirStatus(s, StatusSolicitacao.CONCLUIDA, "Só é possível confirmar um serviço concluído pelo prestador.");
        if (forma == null) {
            throw new RegraNegocioException("Informe a forma de pagamento.");
        }
        if (valor == null || valor.signum() <= 0) {
            throw new RegraNegocioException("Informe o valor pago.");
        }
        Pagamento p = new Pagamento();
        p.setSolicitacao(s);
        p.setForma(forma);
        p.setValor(valor);
        p.setRegistradoEm(agora());
        pagamentos.save(p);
        for (AutorizacaoEntrada a : autorizacoes.findBySolicitacaoAndSituacaoIn(s, NAO_ENCERRADAS)) {
            a.setSituacao(SituacaoAutorizacao.ENCERRADA);
        }
        mudarStatus(s, StatusSolicitacao.FINALIZADA, morador);
        notificacoes.notificar(s.getPrestador().getUsuario(), s, "O morador confirmou a conclusão da solicitação #"
                + s.getId() + " e registrou o pagamento de " + Formatos.moeda(valor) + " (" + forma.getRotulo() + ").");
    }

    /** RF20 e RN12: uma avaliação, de 1 a 5, pelo morador solicitante, após a confirmação. */
    public void avaliar(Long id, Usuario morador, int nota, String comentario) {
        Solicitacao s = doMorador(id, morador);
        exigirStatus(s, StatusSolicitacao.FINALIZADA, "Só é possível avaliar um serviço finalizado.");
        if (avaliacoes.existsBySolicitacao(s)) {
            throw new RegraNegocioException("Este serviço já foi avaliado.");
        }
        if (nota < 1 || nota > 5) {
            throw new RegraNegocioException("A nota deve ser de 1 a 5.");
        }
        Avaliacao a = new Avaliacao();
        a.setSolicitacao(s);
        a.setNota(nota);
        a.setComentario(comentario == null || comentario.isBlank() ? null : comentario.trim());
        a.setCriadaEm(agora());
        avaliacoes.save(a);
        s.getPrestador().registrarAvaliacao(nota);
        notificacoes.notificar(s.getPrestador().getUsuario(), s,
                "Você recebeu nota " + nota + " no serviço #" + s.getId() + ".");
    }

    // ---------------------------------------------------------------- síndico

    /** RF11, RF12, RN05 e RN06: a aprovação define o período de acesso e gera a autorização com código único. */
    public AutorizacaoEntrada aprovar(Long id, Usuario sindico, LocalDate dataInicio, LocalDate dataFim,
                                      LocalTime horaInicio, LocalTime horaFim) {
        Solicitacao s = doCondominio(id, sindico);
        exigirStatus(s, StatusSolicitacao.PENDENTE, "Esta solicitação não está aguardando análise.");
        validarPeriodo(sindico.getCondominio(), dataInicio, dataFim, horaInicio, horaFim);
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setSolicitacao(s);
        a.setSindico(sindico);
        a.setCodigo(novoCodigo());
        a.setDataInicio(dataInicio);
        a.setDataFim(dataFim);
        a.setHoraInicio(horaInicio);
        a.setHoraFim(horaFim);
        a.setSituacao(SituacaoAutorizacao.AGUARDANDO_ACEITE);
        a.setCriadaEm(agora());
        autorizacoes.save(a);
        mudarStatus(s, StatusSolicitacao.APROVADA, sindico);
        String periodo = Formatos.periodo(dataInicio, dataFim, horaInicio, horaFim);
        notificacoes.notificar(s.getPrestador().getUsuario(), s, "Nova solicitação #" + s.getId() + " aprovada pelo síndico: "
                + s.getCategoria().getNome() + ", " + s.getUnidade().getDescricao() + ", " + periodo + ". Aceite ou recuse.");
        notificacoes.notificar(s.getMorador(), s, "Sua solicitação #" + s.getId()
                + " foi aprovada pelo síndico. Aguardando o aceite do prestador.");
        return a;
    }

    /** RF11: a recusa exige justificativa. */
    public void recusar(Long id, Usuario sindico, String justificativa) {
        Solicitacao s = doCondominio(id, sindico);
        exigirStatus(s, StatusSolicitacao.PENDENTE, "Esta solicitação não está aguardando análise.");
        if (justificativa == null || justificativa.isBlank()) {
            throw new RegraNegocioException("Informe a justificativa da recusa.");
        }
        s.setJustificativaRecusa(justificativa.trim());
        mudarStatus(s, StatusSolicitacao.RECUSADA, sindico);
        notificacoes.notificar(s.getMorador(), s, "Sua solicitação #" + s.getId() + " foi recusada pelo síndico: "
                + justificativa.trim());
    }

    // ---------------------------------------------------------------- prestador

    /** RF13: ao aceitar, a autorização passa a valer na portaria. */
    public void aceitar(Long id, Prestador prestador) {
        Solicitacao s = doPrestador(id, prestador);
        exigirStatus(s, StatusSolicitacao.APROVADA, "Esta solicitação não está aguardando sua resposta.");
        AutorizacaoEntrada a = autorizacaoAberta(s);
        a.setSituacao(SituacaoAutorizacao.ATIVA);
        mudarStatus(s, StatusSolicitacao.ACEITA, prestador.getUsuario());
        String periodo = Formatos.periodo(a.getDataInicio(), a.getDataFim(), a.getHoraInicio(), a.getHoraFim());
        notificacoes.notificar(s.getMorador(), s, prestador.getNomeExibicao() + " aceitou a solicitação #" + s.getId()
                + ". Período: " + periodo + ".");
        notificacoes.notificarPerfil(s.getUnidade().getBloco().getCondominio(), Perfil.PORTARIA, s,
                "Entrada autorizada: " + prestador.getNomeExibicao() + ", " + s.getUnidade().getRotulo() + ", " + periodo
                        + ". Código " + a.getCodigo() + ".");
    }

    /** RF13 e RN09: a recusa do prestador cancela a autorização; o morador pode indicar outro prestador. */
    public void recusarPeloPrestador(Long id, Prestador prestador) {
        Solicitacao s = doPrestador(id, prestador);
        exigirStatus(s, StatusSolicitacao.APROVADA, "Esta solicitação não está aguardando sua resposta.");
        cancelarAutorizacoes(s);
        s.setJustificativaRecusa("Recusada pelo prestador " + prestador.getNomeExibicao() + ".");
        mudarStatus(s, StatusSolicitacao.RECUSADA_PRESTADOR, prestador.getUsuario());
        notificacoes.notificar(s.getMorador(), s, prestador.getNomeExibicao() + " recusou a solicitação #" + s.getId()
                + ". Você pode indicar outro prestador.");
        notificacoes.notificarPerfil(s.getUnidade().getBloco().getCondominio(), Perfil.SINDICO, s,
                prestador.getNomeExibicao() + " recusou a solicitação #" + s.getId() + "; a autorização foi cancelada.");
    }

    /** RF18 e RN14: a conclusão registra o serviço executado, o valor, a garantia e, opcionalmente, uma foto. */
    public void concluir(Long id, Prestador prestador, String descricaoExecucao, BigDecimal valor, int garantiaDias,
                         String foto) {
        Solicitacao s = doPrestador(id, prestador);
        exigirStatus(s, StatusSolicitacao.EM_EXECUCAO,
                "Só é possível concluir um serviço em execução (após a entrada na portaria).");
        if (descricaoExecucao == null || descricaoExecucao.isBlank()) {
            throw new RegraNegocioException("Descreva o serviço executado.");
        }
        if (valor == null || valor.signum() <= 0) {
            throw new RegraNegocioException("Informe o valor cobrado.");
        }
        if (garantiaDias < 0 || garantiaDias > 365) {
            throw new RegraNegocioException("A garantia deve ser de 0 a 365 dias.");
        }
        s.setDescricaoExecucao(descricaoExecucao.trim());
        s.setValorCobrado(valor);
        s.setGarantiaDias(garantiaDias);
        if (foto != null) {
            s.setFotoComprovante(foto);
        }
        s.setConcluidaEm(agora());
        mudarStatus(s, StatusSolicitacao.CONCLUIDA, prestador.getUsuario());
        notificacoes.notificar(s.getMorador(), s, prestador.getNomeExibicao() + " concluiu o serviço #" + s.getId()
                + " (" + Formatos.moeda(valor) + "). Confirme a conclusão e registre o pagamento.");
    }

    // ---------------------------------------------------------------- portaria

    /** Primeira entrada registrada na portaria: a solicitação passa a "em execução". */
    void iniciarExecucao(Solicitacao s, Usuario porteiro, LocalTime hora) {
        if (s.getStatus() == StatusSolicitacao.ACEITA) {
            mudarStatus(s, StatusSolicitacao.EM_EXECUCAO, porteiro);
            notificacoes.notificar(s.getMorador(), s, s.getPrestador().getNomeExibicao() + " entrou no condomínio às "
                    + Formatos.hora(hora) + " para o serviço #" + s.getId() + ".");
        }
    }

    // ---------------------------------------------------------------- consultas

    @Transactional(readOnly = true)
    public Solicitacao buscar(Long id) {
        return solicitacoes.findById(id).orElseThrow(() -> new RegraNegocioException("Solicitação não encontrada."));
    }

    @Transactional(readOnly = true)
    public List<HistoricoSolicitacao> historicoDe(Solicitacao s) {
        return historico.findBySolicitacaoOrderByDataHoraAscIdAsc(s);
    }

    @Transactional(readOnly = true)
    public AutorizacaoEntrada autorizacaoAtual(Solicitacao s) {
        return autorizacoes.findFirstBySolicitacaoOrderByIdDesc(s).orElse(null);
    }

    // ---------------------------------------------------------------- regras auxiliares

    /** RN06: período dentro dos horários do regimento, a partir de hoje e com duração máxima de 30 dias. */
    void validarPeriodo(Condominio c, LocalDate inicio, LocalDate fim, LocalTime horaInicio, LocalTime horaFim) {
        if (inicio == null || fim == null || horaInicio == null || horaFim == null) {
            throw new RegraNegocioException("Informe as datas e o horário do período de acesso.");
        }
        if (inicio.isBefore(hoje())) {
            throw new RegraNegocioException("A data inicial não pode estar no passado.");
        }
        if (fim.isBefore(inicio)) {
            throw new RegraNegocioException("A data final deve ser igual ou posterior à data inicial.");
        }
        if (!horaInicio.isBefore(horaFim)) {
            throw new RegraNegocioException("O horário inicial deve ser anterior ao final.");
        }
        long dias = ChronoUnit.DAYS.between(inicio, fim) + 1;
        if (dias > c.getPrazoMaxAutorizacaoDias()) {
            throw new RegraNegocioException("A autorização não pode ultrapassar " + c.getPrazoMaxAutorizacaoDias()
                    + " dias.");
        }
        for (LocalDate d = inicio; !d.isAfter(fim); d = d.plusDays(1)) {
            if (!c.permiteHorario(d, horaInicio, horaFim)) {
                throw new RegraNegocioException("O regimento interno não permite serviços em " + Formatos.data(d)
                        + " das " + Formatos.hora(horaInicio) + " às " + Formatos.hora(horaFim) + ".");
            }
        }
    }

    private void validarDataDesejada(Condominio c, LocalDate data) {
        if (data == null) {
            throw new RegraNegocioException("Informe a data desejada.");
        }
        if (data.isBefore(hoje())) {
            throw new RegraNegocioException("A data desejada não pode estar no passado.");
        }
        if (!c.permiteDia(data)) {
            throw new RegraNegocioException("O regimento interno não permite serviços em " + Formatos.data(data) + ".");
        }
    }

    private Categoria categoriaAtiva(Long categoriaId) {
        Categoria c = categoriaId == null ? null : categorias.findById(categoriaId).orElse(null);
        if (c == null || !c.isAtiva()) {
            throw new RegraNegocioException("Escolha uma categoria de serviço.");
        }
        return c;
    }

    /** RN02, RN03 e RN04. */
    private Prestador prestadorApto(Long prestadorId, Categoria categoria) {
        Prestador p = prestadorId == null ? null : prestadores.findById(prestadorId).orElse(null);
        if (p == null) {
            throw new RegraNegocioException("Escolha um prestador.");
        }
        if (!p.estaApto() || !p.atende(categoria)) {
            throw new RegraNegocioException("Este prestador não está apto a atender a categoria escolhida.");
        }
        return p;
    }

    private Solicitacao doMorador(Long id, Usuario morador) {
        Solicitacao s = buscar(id);
        if (!s.getMorador().getId().equals(morador.getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        return s;
    }

    private Solicitacao doCondominio(Long id, Usuario sindico) {
        Solicitacao s = buscar(id);
        if (!s.getUnidade().getBloco().getCondominio().getId().equals(sindico.getCondominio().getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        return s;
    }

    private Solicitacao doPrestador(Long id, Prestador prestador) {
        Solicitacao s = buscar(id);
        if (!s.getPrestador().getId().equals(prestador.getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        return s;
    }

    private void exigirStatus(Solicitacao s, StatusSolicitacao esperado, String mensagem) {
        if (s.getStatus() != esperado) {
            throw new RegraNegocioException(mensagem);
        }
    }

    private AutorizacaoEntrada autorizacaoAberta(Solicitacao s) {
        return autorizacoes.findBySolicitacaoAndSituacaoIn(s, NAO_ENCERRADAS).stream().findFirst()
                .orElseThrow(() -> new RegraNegocioException("A solicitação não tem autorização de entrada."));
    }

    void cancelarAutorizacoes(Solicitacao s) {
        for (AutorizacaoEntrada a : autorizacoes.findBySolicitacaoAndSituacaoIn(s, NAO_ENCERRADAS)) {
            a.setSituacao(SituacaoAutorizacao.CANCELADA);
        }
    }

    void mudarStatus(Solicitacao s, StatusSolicitacao novo, Usuario responsavel) {
        StatusSolicitacao anterior = s.getStatus();
        s.setStatus(novo);
        registrarHistorico(s, responsavel, anterior);
    }

    private void registrarHistorico(Solicitacao s, Usuario responsavel, StatusSolicitacao anterior) {
        historico.save(new HistoricoSolicitacao(s, responsavel, anterior, s.getStatus(), agora()));
    }

    private String novoCodigo() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder(prefixoCodigo).append('-');
            for (int i = 0; i < 4; i++) {
                sb.append(LETRAS_CODIGO.charAt(random.nextInt(LETRAS_CODIGO.length())));
            }
            codigo = sb.toString();
        } while (autorizacoes.existsByCodigo(codigo));
        return codigo;
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(clock).withNano(0);
    }

    private LocalDate hoje() {
        return LocalDate.now(clock);
    }
}
