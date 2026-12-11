package br.edu.faesa.condominio.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.faesa.condominio.config.RelogioConfig;
import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.HorarioPermitido;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Testes unitários (JUnit e Mockito) das regras do ciclo da solicitação (Anexo A: CT03, CT05, CT06, CT07). */
class SolicitacaoServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 19);

    private SolicitacaoRepository solicitacoes;
    private AutorizacaoEntradaRepository autorizacoes;
    private RegistroAcessoRepository registros;
    private AvaliacaoRepository avaliacoes;
    private NotificacaoService notificacoes;
    private SolicitacaoService service;
    private Condominio condominio;
    private Usuario morador;
    private Usuario sindico;
    private Prestador prestador;

    @BeforeEach
    void preparar() {
        solicitacoes = mock(SolicitacaoRepository.class);
        autorizacoes = mock(AutorizacaoEntradaRepository.class);
        registros = mock(RegistroAcessoRepository.class);
        avaliacoes = mock(AvaliacaoRepository.class);
        notificacoes = mock(NotificacaoService.class);
        Clock clock = Clock.fixed(HOJE.atTime(9, 40).atZone(RelogioConfig.FUSO).toInstant(), RelogioConfig.FUSO);
        service = new SolicitacaoService(solicitacoes, mock(PrestadorRepository.class), mock(CategoriaRepository.class),
                autorizacoes, registros, mock(PagamentoRepository.class), avaliacoes,
                mock(HistoricoSolicitacaoRepository.class), notificacoes, clock, "PF");

        condominio = new Condominio("Residencial de teste");
        condominio.setId(1L);
        for (int dia = 1; dia <= 5; dia++) {
            condominio.getHorarios().add(new HorarioPermitido(condominio, dia, LocalTime.of(8, 0), LocalTime.of(17, 0)));
        }
        condominio.getHorarios().add(new HorarioPermitido(condominio, 6, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        Bloco bloco = new Bloco(condominio, "A");
        Unidade unidade = new Unidade(bloco, "101");
        morador = usuario(10L, unidade);
        sindico = usuario(20L, null);
        prestador = new Prestador();
        prestador.setId(30L);
        prestador.setUsuario(usuario(30L, null));
        prestador.setNomeFantasia("Hidro Reparos");
    }

    private Usuario usuario(Long id, Unidade unidade) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNome("Usuário " + id);
        u.setCondominio(condominio);
        u.setUnidade(unidade);
        u.setSituacao(SituacaoCadastro.ATIVO);
        return u;
    }

    private Solicitacao solicitacao(Long id, StatusSolicitacao status) {
        Solicitacao s = new Solicitacao();
        s.setId(id);
        s.setMorador(morador);
        s.setUnidade(morador.getUnidade());
        s.setPrestador(prestador);
        s.setCategoria(new Categoria("Hidráulica"));
        s.setDescricao("Teste");
        s.setStatus(status);
        when(solicitacoes.findById(id)).thenReturn(Optional.of(s));
        return s;
    }

    @Test
    @DisplayName("CT03 / RN06: período no sábado das 14h às 16h é rejeitado")
    void periodoForaDoRegimento() {
        LocalDate sabado = LocalDate.of(2026, 10, 24);
        RegraNegocioException e = assertThrows(RegraNegocioException.class, () ->
                service.validarPeriodo(condominio, sabado, sabado, LocalTime.of(14, 0), LocalTime.of(16, 0)));
        assertTrue(e.getMessage().contains("regimento"));
    }

    @Test
    @DisplayName("CT03 / RN06: período de 35 dias é rejeitado")
    void periodoLongoDemais() {
        RegraNegocioException e = assertThrows(RegraNegocioException.class, () ->
                service.validarPeriodo(condominio, HOJE, HOJE.plusDays(34), LocalTime.of(8, 0), LocalTime.of(12, 0)));
        assertTrue(e.getMessage().contains("30 dias"));
    }

    @Test
    @DisplayName("RN06: período no passado é rejeitado")
    void periodoNoPassado() {
        assertThrows(RegraNegocioException.class, () ->
                service.validarPeriodo(condominio, HOJE.minusDays(1), HOJE, LocalTime.of(8, 0), LocalTime.of(12, 0)));
    }

    @Test
    @DisplayName("RF12 / RN05: aprovar gera autorização com código único e muda a situação para APROVADA")
    void aprovarGeraAutorizacao() {
        Solicitacao s = solicitacao(1024L, StatusSolicitacao.PENDENTE);
        AutorizacaoEntrada a = service.aprovar(1024L, sindico, HOJE.plusDays(1), HOJE.plusDays(1),
                LocalTime.of(8, 0), LocalTime.of(12, 0));
        assertEquals(StatusSolicitacao.APROVADA, s.getStatus());
        assertEquals(SituacaoAutorizacao.AGUARDANDO_ACEITE, a.getSituacao());
        assertTrue(a.getCodigo().matches("PF-[A-Z2-9]{4}"));
        verify(notificacoes).notificar(eq(prestador.getUsuario()), eq(s), anyString());
    }

    @Test
    @DisplayName("CT05 / RN10: cancelar a solicitação em execução é rejeitado")
    void cancelarEmExecucao() {
        Solicitacao s = solicitacao(1021L, StatusSolicitacao.EM_EXECUCAO);
        assertThrows(RegraNegocioException.class, () -> service.cancelar(1021L, morador));
        assertEquals(StatusSolicitacao.EM_EXECUCAO, s.getStatus());
    }

    @Test
    @DisplayName("CT05 / RN10: cancelar depois de uma entrada registrada é rejeitado")
    void cancelarDepoisDaEntrada() {
        Solicitacao s = solicitacao(1019L, StatusSolicitacao.ACEITA);
        when(registros.existsByAutorizacaoSolicitacaoAndTipo(s, TipoRegistro.ENTRADA)).thenReturn(true);
        assertThrows(RegraNegocioException.class, () -> service.cancelar(1019L, morador));
        assertEquals(StatusSolicitacao.ACEITA, s.getStatus());
    }

    @Test
    @DisplayName("RN11: o morador não acessa a solicitação de outro morador")
    void solicitacaoDeOutroMorador() {
        solicitacao(1022L, StatusSolicitacao.PENDENTE);
        Usuario outro = usuario(99L, morador.getUnidade());
        assertThrows(RegraNegocioException.class, () -> service.cancelar(1022L, outro));
    }

    @Test
    @DisplayName("CT06 / RN12: o mesmo serviço não pode ser avaliado duas vezes")
    void avaliacaoDuplicada() {
        Solicitacao s = solicitacao(1015L, StatusSolicitacao.FINALIZADA);
        when(avaliacoes.existsBySolicitacao(s)).thenReturn(true);
        RegraNegocioException e = assertThrows(RegraNegocioException.class, () -> service.avaliar(1015L, morador, 5, null));
        assertTrue(e.getMessage().contains("já foi avaliado"));
    }

    @Test
    @DisplayName("RN12: nota fora de 1 a 5 é rejeitada")
    void notaInvalida() {
        solicitacao(1015L, StatusSolicitacao.FINALIZADA);
        assertThrows(RegraNegocioException.class, () -> service.avaliar(1015L, morador, 6, null));
    }

    @Test
    @DisplayName("CT07 / RN09: a recusa do prestador cancela a autorização e notifica o morador")
    void recusaDoPrestador() {
        Solicitacao s = solicitacao(1025L, StatusSolicitacao.APROVADA);
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setCodigo("PF-5H2N");
        a.setSituacao(SituacaoAutorizacao.AGUARDANDO_ACEITE);
        when(autorizacoes.findBySolicitacaoAndSituacaoIn(eq(s), any())).thenReturn(List.of(a));
        service.recusarPeloPrestador(1025L, prestador);
        assertEquals(StatusSolicitacao.RECUSADA_PRESTADOR, s.getStatus());
        assertEquals(SituacaoAutorizacao.CANCELADA, a.getSituacao());
        verify(notificacoes).notificar(eq(morador), eq(s), anyString());
    }

    @Test
    @DisplayName("RF18: só é possível concluir um serviço em execução")
    void concluirAntesDaEntrada() {
        solicitacao(1025L, StatusSolicitacao.ACEITA);
        assertThrows(RegraNegocioException.class, () ->
                service.concluir(1025L, prestador, "Troca", new BigDecimal("100"), 30, null));
    }

    @Test
    @DisplayName("RN13: a confirmação registra o pagamento e finaliza a solicitação")
    void confirmarConclusao() {
        Solicitacao s = solicitacao(1020L, StatusSolicitacao.CONCLUIDA);
        s.setConcluidaEm(LocalDateTime.of(2026, 10, 17, 11, 30));
        service.confirmarConclusao(1020L, morador, br.edu.faesa.condominio.domain.Enums.FormaPagamento.PIX,
                new BigDecimal("150.00"));
        assertEquals(StatusSolicitacao.FINALIZADA, s.getStatus());
    }
}
