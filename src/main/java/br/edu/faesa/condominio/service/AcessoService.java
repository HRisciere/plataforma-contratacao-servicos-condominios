package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.RegistroAcesso;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.RegistroAcessoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registro de entrada e saída de prestadores na portaria (RF16, RF17, RF23, RN07, RN08). */
@Service
@Transactional
public class AcessoService {

    private final AutorizacaoEntradaRepository autorizacoes;
    private final RegistroAcessoRepository registros;
    private final SolicitacaoService solicitacoes;
    private final Clock clock;

    public AcessoService(AutorizacaoEntradaRepository autorizacoes, RegistroAcessoRepository registros,
                         SolicitacaoService solicitacoes, Clock clock) {
        this.autorizacoes = autorizacoes;
        this.registros = registros;
        this.solicitacoes = solicitacoes;
        this.clock = clock;
    }

    /** Resultado da conferência do código na portaria. */
    public record Validacao(AutorizacaoEntrada autorizacao, boolean valida, String mensagem) {
    }

    /** Autorização vigente no dia, com o último registro de acesso (para saber se o prestador está dentro). */
    public record AutorizacaoDoDia(AutorizacaoEntrada autorizacao, RegistroAcesso ultimoRegistro) {
        public boolean isDentro() {
            return ultimoRegistro != null && ultimoRegistro.getTipo() == TipoRegistro.ENTRADA;
        }

        public boolean isSaiu() {
            return ultimoRegistro != null && ultimoRegistro.getTipo() == TipoRegistro.SAIDA;
        }
    }

    /**
     * Confere o código informado pelo prestador. Se a autorização existir mas não for válida agora,
     * a entrada é negada e a tentativa fica registrada (RN07).
     */
    public Validacao validar(String codigo, Usuario porteiro) {
        String c = codigo == null ? "" : codigo.trim().toUpperCase();
        AutorizacaoEntrada a = autorizacoes.findByCodigoIgnoreCase(c).orElse(null);
        if (a == null || !doCondominio(a, porteiro.getCondominio())) {
            return new Validacao(null, false, "Código " + (c.isEmpty() ? "" : c + " ") + "não encontrado.");
        }
        LocalDateTime agora = agora();
        if (!a.estaValida(agora)) {
            String motivo = motivoInvalidez(a);
            registros.save(new RegistroAcesso(a, porteiro, TipoRegistro.NEGADO, agora, motivo));
            return new Validacao(a, false, "Entrada negada. " + motivo + " Tentativa registrada às "
                    + Formatos.hora(agora.toLocalTime()) + ".");
        }
        return new Validacao(a, true, "Autorização válida. Confira o documento com foto e confirme a entrada.");
    }

    /**
     * RF16: grava a entrada após a conferência do documento; a autorização é validada de novo (RN07).
     * A negativa é registrada mesmo com a exceção, por isso a transação não é desfeita nesse caso.
     */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public RegistroAcesso registrarEntrada(Long autorizacaoId, Usuario porteiro) {
        AutorizacaoEntrada a = buscar(autorizacaoId, porteiro);
        LocalDateTime agora = agora();
        if (!a.estaValida(agora)) {
            String motivo = motivoInvalidez(a);
            registros.save(new RegistroAcesso(a, porteiro, TipoRegistro.NEGADO, agora, motivo));
            throw new RegraNegocioException("Entrada negada. " + motivo);
        }
        RegistroAcesso ultimo = registros.findFirstByAutorizacaoOrderByDataHoraDescIdDesc(a).orElse(null);
        if (ultimo != null && ultimo.getTipo() == TipoRegistro.ENTRADA) {
            throw new RegraNegocioException("Já existe uma entrada em aberto para esta autorização.");
        }
        RegistroAcesso r = registros.save(new RegistroAcesso(a, porteiro, TipoRegistro.ENTRADA, agora, null));
        solicitacoes.iniciarExecucao(a.getSolicitacao(), porteiro, agora.toLocalTime());
        return r;
    }

    /** RF17 e RN08: a saída só pode ser registrada para uma entrada em aberto. */
    public RegistroAcesso registrarSaida(Long autorizacaoId, Usuario porteiro) {
        AutorizacaoEntrada a = buscar(autorizacaoId, porteiro);
        RegistroAcesso ultimo = registros.findFirstByAutorizacaoOrderByDataHoraDescIdDesc(a).orElse(null);
        if (ultimo == null || ultimo.getTipo() != TipoRegistro.ENTRADA) {
            throw new RegraNegocioException("Não há entrada em aberto para registrar a saída.");
        }
        return registros.save(new RegistroAcesso(a, porteiro, TipoRegistro.SAIDA, agora(), null));
    }

    @Transactional(readOnly = true)
    public List<AutorizacaoDoDia> vigentesHoje(Condominio condominio) {
        return autorizacoes.listarVigentes(condominio, SituacaoAutorizacao.ATIVA, LocalDate.now(clock)).stream()
                .map(a -> new AutorizacaoDoDia(a, registros.findFirstByAutorizacaoOrderByDataHoraDescIdDesc(a).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RegistroAcesso> ultimos(Condominio condominio, int quantidade) {
        return registros.ultimos(condominio, Limit.of(quantidade));
    }

    /** RF23: registros de um período, mais recentes primeiro. */
    @Transactional(readOnly = true)
    public List<RegistroAcesso> doPeriodo(Condominio condominio, LocalDate de, LocalDate ate) {
        return registros.listarPorPeriodo(condominio, de.atStartOfDay(), ate.plusDays(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public List<RegistroAcesso> daAutorizacao(AutorizacaoEntrada a) {
        return registros.findByAutorizacaoOrderByDataHora(a);
    }

    private String motivoInvalidez(AutorizacaoEntrada a) {
        return switch (a.getSituacao()) {
            case AGUARDANDO_ACEITE -> "O prestador ainda não aceitou a solicitação.";
            case CANCELADA -> "A autorização " + a.getCodigo() + " foi cancelada.";
            case ENCERRADA -> "A autorização " + a.getCodigo() + " já foi encerrada.";
            case ATIVA -> "A autorização " + a.getCodigo() + " vale somente em "
                    + Formatos.periodo(a.getDataInicio(), a.getDataFim(), a.getHoraInicio(), a.getHoraFim()) + ".";
        };
    }

    private AutorizacaoEntrada buscar(Long id, Usuario porteiro) {
        AutorizacaoEntrada a = autorizacoes.findById(id).orElse(null);
        if (a == null || !doCondominio(a, porteiro.getCondominio())) {
            throw new RegraNegocioException("Autorização não encontrada.");
        }
        return a;
    }

    private boolean doCondominio(AutorizacaoEntrada a, Condominio c) {
        return c != null && a.getSolicitacao().getUnidade().getBloco().getCondominio().getId().equals(c.getId());
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
