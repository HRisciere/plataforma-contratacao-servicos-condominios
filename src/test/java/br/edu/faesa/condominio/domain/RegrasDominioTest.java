package br.edu.faesa.condominio.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Testes unitários das regras que ficam nas próprias entidades (Anexo A: CT01, CT04, CT06; RN06). */
class RegrasDominioTest {

    private static Prestador prestador(String media, int total) {
        Usuario u = new Usuario();
        u.setNome("Prestador de teste");
        u.setSituacao(SituacaoCadastro.ATIVO);
        Prestador p = new Prestador();
        p.setUsuario(u);
        p.setMediaAvaliacao(new BigDecimal(media));
        p.setTotalAvaliacoes(total);
        return p;
    }

    @Test
    @DisplayName("CT01 / RN03: prestador com média 3,6 e 11 avaliações não está apto")
    void mediaAbaixoDoMinimo() {
        assertFalse(prestador("3.6", 11).estaApto());
    }

    @Test
    @DisplayName("CT01 / RN03: prestador novo (2 avaliações) está apto e é identificado como novo")
    void prestadorNovo() {
        Prestador p = prestador("5.0", 2);
        assertTrue(p.estaApto());
        assertTrue(p.isNovo());
    }

    @Test
    @DisplayName("RN03: média exatamente 4,0 é suficiente")
    void mediaNoLimite() {
        assertTrue(prestador("4.0", 10).estaApto());
    }

    @Test
    @DisplayName("RN04: prestador bloqueado não está apto")
    void bloqueado() {
        Prestador p = prestador("4.9", 31);
        p.setBloqueado(true);
        assertFalse(p.estaApto());
    }

    @Test
    @DisplayName("RN01 / RN02: prestador com cadastro pendente não está apto")
    void cadastroPendente() {
        Prestador p = prestador("4.9", 31);
        p.getUsuario().setSituacao(SituacaoCadastro.PENDENTE);
        assertFalse(p.estaApto());
    }

    @Test
    @DisplayName("CT06 / RN12: média 4,6 com 15 avaliações + nota 5 = média 4,6 com 16 avaliações")
    void recalculoDaMedia() {
        Prestador p = prestador("4.6", 15);
        p.registrarAvaliacao(5);
        assertEquals(new BigDecimal("4.6"), p.getMediaAvaliacao());
        assertEquals(16, p.getTotalAvaliacoes());
    }

    @Test
    @DisplayName("RNF05: documento mascarado para a portaria")
    void documentoMascarado() {
        Prestador p = prestador("4.2", 9);
        p.setDocumento("12345678901");
        assertEquals("***.456.789-**", p.getDocumentoMascarado());
    }

    @Test
    @DisplayName("CT04 / RN07: autorização PF-9X4T, válida em 16/10 das 8h às 12h, não vale em 19/10 às 9h02")
    void autorizacaoVencida() {
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setCodigo("PF-9X4T");
        a.setDataInicio(LocalDate.of(2026, 10, 16));
        a.setDataFim(LocalDate.of(2026, 10, 16));
        a.setHoraInicio(LocalTime.of(8, 0));
        a.setHoraFim(LocalTime.of(12, 0));
        a.setSituacao(SituacaoAutorizacao.ATIVA);
        assertFalse(a.estaValida(LocalDateTime.of(2026, 10, 19, 9, 2)));
        assertTrue(a.estaValida(LocalDateTime.of(2026, 10, 16, 9, 0)));
        assertFalse(a.estaValida(LocalDateTime.of(2026, 10, 16, 12, 30)));
    }

    @Test
    @DisplayName("RN07: autorização ainda não aceita pelo prestador não é válida")
    void autorizacaoAguardandoAceite() {
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setDataInicio(LocalDate.of(2026, 10, 19));
        a.setDataFim(LocalDate.of(2026, 10, 19));
        a.setHoraInicio(LocalTime.of(8, 0));
        a.setHoraFim(LocalTime.of(17, 0));
        a.setSituacao(SituacaoAutorizacao.AGUARDANDO_ACEITE);
        assertFalse(a.estaValida(LocalDateTime.of(2026, 10, 19, 10, 0)));
    }

    @Test
    @DisplayName("RN06: o regimento permite serviços só nos dias e horários cadastrados")
    void regimento() {
        Condominio c = new Condominio("Teste");
        for (int dia = 1; dia <= 5; dia++) {
            c.getHorarios().add(new HorarioPermitido(c, dia, LocalTime.of(8, 0), LocalTime.of(17, 0)));
        }
        c.getHorarios().add(new HorarioPermitido(c, 6, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        LocalDate segunda = LocalDate.of(2026, 10, 19);
        LocalDate sabado = LocalDate.of(2026, 10, 24);
        LocalDate domingo = LocalDate.of(2026, 10, 25);
        assertTrue(c.permiteHorario(segunda, LocalTime.of(8, 0), LocalTime.of(17, 0)));
        assertTrue(c.permiteHorario(sabado, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        assertFalse(c.permiteHorario(sabado, LocalTime.of(14, 0), LocalTime.of(16, 0)));
        assertFalse(c.permiteHorario(domingo, LocalTime.of(9, 0), LocalTime.of(10, 0)));
        assertFalse(c.permiteHorario(segunda, LocalTime.of(18, 0), LocalTime.of(20, 0)));
    }
}
