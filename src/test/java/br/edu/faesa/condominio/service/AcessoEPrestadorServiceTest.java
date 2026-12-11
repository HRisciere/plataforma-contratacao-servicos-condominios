package br.edu.faesa.condominio.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.faesa.condominio.config.RelogioConfig;
import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.RegistroAcesso;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.RegistroAcessoRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** Testes unitários da portaria e do bloqueio de prestadores (Anexo A: CT02, CT04; RN04, RN07, RN08). */
class AcessoEPrestadorServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 10, 19);

    private Clock clock;
    private Condominio condominio;
    private Usuario porteiro;
    private Usuario sindico;
    private Prestador prestador;
    private Solicitacao solicitacao;

    @BeforeEach
    void preparar() {
        clock = Clock.fixed(HOJE.atTime(9, 2).atZone(RelogioConfig.FUSO).toInstant(), RelogioConfig.FUSO);
        condominio = new Condominio("Residencial de teste");
        condominio.setId(1L);
        Unidade unidade = new Unidade(new Bloco(condominio, "B"), "801");
        porteiro = usuario(2L);
        sindico = usuario(3L);
        prestador = new Prestador();
        prestador.setId(4L);
        prestador.setUsuario(usuario(4L));
        prestador.setNomeFantasia("Clima Total");
        solicitacao = new Solicitacao();
        solicitacao.setId(1019L);
        solicitacao.setUnidade(unidade);
        solicitacao.setPrestador(prestador);
        solicitacao.setMorador(usuario(5L));
        solicitacao.setStatus(StatusSolicitacao.ACEITA);
    }

    private Usuario usuario(Long id) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNome("Usuário " + id);
        u.setCondominio(condominio);
        u.setSituacao(SituacaoCadastro.ATIVO);
        return u;
    }

    private AutorizacaoEntrada autorizacao(LocalDate dia, SituacaoAutorizacao situacao) {
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setId(77L);
        a.setSolicitacao(solicitacao);
        a.setCodigo("PF-9X4T");
        a.setDataInicio(dia);
        a.setDataFim(dia);
        a.setHoraInicio(LocalTime.of(8, 0));
        a.setHoraFim(LocalTime.of(12, 0));
        a.setSituacao(situacao);
        return a;
    }

    @Test
    @DisplayName("CT04 / RN07: código vencido é negado e a tentativa fica registrada")
    void codigoVencidoNegado() {
        AutorizacaoEntradaRepository autorizacoes = mock(AutorizacaoEntradaRepository.class);
        RegistroAcessoRepository registros = mock(RegistroAcessoRepository.class);
        SolicitacaoService solicitacoes = mock(SolicitacaoService.class);
        AutorizacaoEntrada a = autorizacao(HOJE.minusDays(3), SituacaoAutorizacao.ATIVA);
        when(autorizacoes.findByCodigoIgnoreCase("PF-9X4T")).thenReturn(Optional.of(a));
        AcessoService acesso = new AcessoService(autorizacoes, registros, solicitacoes, clock);

        AcessoService.Validacao v = acesso.validar(" pf-9x4t ", porteiro);

        assertFalse(v.valida());
        assertTrue(v.mensagem().contains("negada"));
        ArgumentCaptor<RegistroAcesso> registro = ArgumentCaptor.forClass(RegistroAcesso.class);
        verify(registros).save(registro.capture());
        assertEquals(TipoRegistro.NEGADO, registro.getValue().getTipo());
        assertEquals(HOJE.atTime(9, 2), registro.getValue().getDataHora());
        verify(solicitacoes, never()).iniciarExecucao(any(), any(), any());
    }

    @Test
    @DisplayName("RN07: código válido no período é aceito e a entrada inicia a execução")
    void entradaValida() {
        AutorizacaoEntradaRepository autorizacoes = mock(AutorizacaoEntradaRepository.class);
        RegistroAcessoRepository registros = mock(RegistroAcessoRepository.class);
        SolicitacaoService solicitacoes = mock(SolicitacaoService.class);
        AutorizacaoEntrada a = autorizacao(HOJE, SituacaoAutorizacao.ATIVA);
        when(autorizacoes.findById(77L)).thenReturn(Optional.of(a));
        when(registros.findFirstByAutorizacaoOrderByDataHoraDescIdDesc(a)).thenReturn(Optional.empty());
        when(registros.save(any())).thenAnswer(i -> i.getArgument(0));
        AcessoService acesso = new AcessoService(autorizacoes, registros, solicitacoes, clock);

        RegistroAcesso r = acesso.registrarEntrada(77L, porteiro);

        assertEquals(TipoRegistro.ENTRADA, r.getTipo());
        verify(solicitacoes).iniciarExecucao(eq(solicitacao), eq(porteiro), any());
    }

    @Test
    @DisplayName("RN08: saída sem entrada em aberto é rejeitada")
    void saidaSemEntrada() {
        AutorizacaoEntradaRepository autorizacoes = mock(AutorizacaoEntradaRepository.class);
        RegistroAcessoRepository registros = mock(RegistroAcessoRepository.class);
        AutorizacaoEntrada a = autorizacao(HOJE, SituacaoAutorizacao.ATIVA);
        when(autorizacoes.findById(77L)).thenReturn(Optional.of(a));
        when(registros.findFirstByAutorizacaoOrderByDataHoraDescIdDesc(a)).thenReturn(Optional.empty());
        AcessoService acesso = new AcessoService(autorizacoes, registros, mock(SolicitacaoService.class), clock);

        assertThrows(RegraNegocioException.class, () -> acesso.registrarSaida(77L, porteiro));
    }

    @Test
    @DisplayName("CT02 / RN04: o bloqueio cancela as autorizações futuras e devolve os pedidos ao morador")
    void bloqueioDePrestador() {
        PrestadorRepository prestadores = mock(PrestadorRepository.class);
        SolicitacaoRepository solicitacoesRepo = mock(SolicitacaoRepository.class);
        AutorizacaoEntradaRepository autorizacoes = mock(AutorizacaoEntradaRepository.class);
        SolicitacaoService solicitacaoService = mock(SolicitacaoService.class);
        NotificacaoService notificacoes = mock(NotificacaoService.class);
        AutorizacaoEntrada futura = autorizacao(HOJE.plusDays(2), SituacaoAutorizacao.AGUARDANDO_ACEITE);
        when(prestadores.findById(4L)).thenReturn(Optional.of(prestador));
        when(autorizacoes.listarFuturasDoPrestador(eq(prestador), any(), eq(HOJE))).thenReturn(List.of(futura));
        when(solicitacoesRepo.findByPrestadorAndStatusInOrderByIdDesc(eq(prestador), any())).thenReturn(List.of(solicitacao));
        PrestadorService service = new PrestadorService(prestadores, solicitacoesRepo, autorizacoes, solicitacaoService,
                notificacoes, clock);

        service.bloquear(4L, "Danos no elevador de serviço", sindico);

        assertTrue(prestador.isBloqueado());
        assertEquals("Danos no elevador de serviço", prestador.getMotivoBloqueio());
        assertEquals(SituacaoAutorizacao.CANCELADA, futura.getSituacao());
        assertFalse(prestador.estaApto());
        verify(solicitacaoService).mudarStatus(solicitacao, StatusSolicitacao.RECUSADA_PRESTADOR, sindico);
        verify(notificacoes).notificar(eq(solicitacao.getMorador()), eq(solicitacao), anyString());
    }

    @Test
    @DisplayName("RN04: o bloqueio exige motivo")
    void bloqueioSemMotivo() {
        PrestadorRepository prestadores = mock(PrestadorRepository.class);
        when(prestadores.findById(4L)).thenReturn(Optional.of(prestador));
        PrestadorService service = new PrestadorService(prestadores, mock(SolicitacaoRepository.class),
                mock(AutorizacaoEntradaRepository.class), mock(SolicitacaoService.class), mock(NotificacaoService.class), clock);
        assertThrows(RegraNegocioException.class, () -> service.bloquear(4L, " ", sindico));
    }
}
