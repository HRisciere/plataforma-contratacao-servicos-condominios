package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Periodo;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.HorarioPermitido;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.AcessoService;
import br.edu.faesa.condominio.service.CadastroService;
import br.edu.faesa.condominio.service.CondominioService;
import br.edu.faesa.condominio.service.CondominioService.Intervalo;
import br.edu.faesa.condominio.service.ConsultaService;
import br.edu.faesa.condominio.service.PainelService;
import br.edu.faesa.condominio.service.PrestadorService;
import br.edu.faesa.condominio.service.RegraNegocioException;
import br.edu.faesa.condominio.service.SolicitacaoService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Área do síndico (RF03, RF06, RF11, RF12, RF21 a RF24). */
@Controller
@RequestMapping("/sindico")
public class SindicoController {

    private final UsuarioAtual usuarioAtual;
    private final SolicitacaoService solicitacoes;
    private final ConsultaService consultas;
    private final PainelService painel;
    private final AcessoService acessos;
    private final CadastroService cadastros;
    private final PrestadorService prestadores;
    private final CondominioService condominio;
    private final UnidadeRepository unidades;
    private final Clock clock;

    public SindicoController(UsuarioAtual usuarioAtual, SolicitacaoService solicitacoes, ConsultaService consultas,
                             PainelService painel, AcessoService acessos, CadastroService cadastros,
                             PrestadorService prestadores, CondominioService condominio, UnidadeRepository unidades,
                             Clock clock) {
        this.usuarioAtual = usuarioAtual;
        this.solicitacoes = solicitacoes;
        this.consultas = consultas;
        this.painel = painel;
        this.acessos = acessos;
        this.cadastros = cadastros;
        this.prestadores = prestadores;
        this.condominio = condominio;
        this.unidades = unidades;
        this.clock = clock;
    }

    @GetMapping
    public String painel(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = condominioDe(logado, model);
        model.addAttribute("ind", painel.indicadores(c));
        model.addAttribute("pendentes", consultas.pendentes(c));
        model.addAttribute("vigentes", acessos.vigentesHoje(c));
        model.addAttribute("andamento", consultas.doCondominio(c, EnumSet.of(StatusSolicitacao.APROVADA,
                StatusSolicitacao.ACEITA, StatusSolicitacao.EM_EXECUCAO, StatusSolicitacao.CONCLUIDA)));
        model.addAttribute("ultimos", acessos.ultimos(c, 5));
        return "sindico/painel";
    }

    @GetMapping("/solicitacoes")
    public String lista(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(required = false) StatusSolicitacao status,
                        Model model) {
        Condominio c = condominioDe(logado, model);
        model.addAttribute("itens", consultas.doCondominio(c, status == null ? null : EnumSet.of(status)));
        model.addAttribute("status", status);
        model.addAttribute("todosStatus", StatusSolicitacao.values());
        return "sindico/solicitacoes";
    }

    @GetMapping("/solicitacoes/{id}")
    public String analisar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, Model model) {
        Condominio c = condominioDe(logado, model);
        Solicitacao s = solicitacoes.buscar(id);
        if (!s.getUnidade().getBloco().getCondominio().getId().equals(c.getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        AutorizacaoEntrada a = solicitacoes.autorizacaoAtual(s);
        model.addAttribute("item", consultas.item(s));
        model.addAttribute("historico", solicitacoes.historicoDe(s));
        model.addAttribute("registros", a == null ? List.of() : acessos.daAutorizacao(a));
        // Sugestão de período a partir da data e do turno pedidos pelo morador.
        LocalTime inicio = s.getPeriodo() == Periodo.MANHA ? LocalTime.of(8, 0) : LocalTime.of(13, 0);
        LocalTime fim = s.getPeriodo() == Periodo.MANHA ? LocalTime.of(12, 0) : LocalTime.of(17, 0);
        model.addAttribute("sugInicio", inicio);
        model.addAttribute("sugFim", fim);
        model.addAttribute("sugDentroRegimento", c.permiteHorario(s.getDataDesejada(), inicio, fim));
        model.addAttribute("regimento", resumoRegimento(c));
        return "sindico/analisar";
    }

    @PostMapping("/solicitacoes/{id}/aprovar")
    public String aprovar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime horaInicio,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime horaFim,
                          RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        try {
            AutorizacaoEntrada a = solicitacoes.aprovar(id, eu, dataInicio, dataFim, horaInicio, horaFim);
            ra.addFlashAttribute("sucesso", "Solicitação #" + id + " aprovada. Código da autorização: " + a.getCodigo() + ".");
            return "redirect:/sindico";
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
            return "redirect:/sindico/solicitacoes/" + id;
        }
    }

    @PostMapping("/solicitacoes/{id}/recusar")
    public String recusar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                          @RequestParam(required = false) String justificativa, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        try {
            solicitacoes.recusar(id, eu, justificativa);
            ra.addFlashAttribute("sucesso", "Solicitação #" + id + " recusada.");
            return "redirect:/sindico";
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
            return "redirect:/sindico/solicitacoes/" + id;
        }
    }

    @GetMapping("/cadastros")
    public String cadastros(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = condominioDe(logado, model);
        model.addAttribute("pendentes", cadastros.pendentes(c));
        return "sindico/cadastros";
    }

    @PostMapping("/cadastros/{id}/aprovar")
    public String aprovarCadastro(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/sindico/cadastros", "Cadastro aprovado.", () -> cadastros.aprovar(id, eu));
    }

    @PostMapping("/cadastros/{id}/recusar")
    public String recusarCadastro(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/sindico/cadastros", "Cadastro recusado.", () -> cadastros.recusar(id, eu));
    }

    @GetMapping("/prestadores")
    public String prestadores(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = condominioDe(logado, model);
        model.addAttribute("prestadores", prestadores.doCondominio(c));
        return "sindico/prestadores";
    }

    @PostMapping("/prestadores/{id}/bloquear")
    public String bloquear(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                           @RequestParam(required = false) String motivo, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/sindico/prestadores", "Prestador bloqueado.", () -> prestadores.bloquear(id, motivo, eu));
    }

    @PostMapping("/prestadores/{id}/desbloquear")
    public String desbloquear(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/sindico/prestadores", "Prestador desbloqueado.", () -> prestadores.desbloquear(id, eu));
    }

    @GetMapping("/registros")
    public String registros(@AuthenticationPrincipal UsuarioLogado logado,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                            Model model) {
        Condominio c = condominioDe(logado, model);
        LocalDate hoje = LocalDate.now(clock);
        LocalDate inicio = de == null ? hoje.minusDays(7) : de;
        LocalDate fim = ate == null ? hoje : ate;
        model.addAttribute("de", inicio);
        model.addAttribute("ate", fim);
        model.addAttribute("registros", acessos.doPeriodo(c, inicio, fim));
        return "sindico/registros";
    }

    @GetMapping("/regras")
    public String regras(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = condominioDe(logado, model);
        Map<Integer, HorarioPermitido> porDia = new LinkedHashMap<>();
        for (int d = 1; d <= 7; d++) {
            porDia.put(d, null);
        }
        c.getHorarios().forEach(h -> porDia.put(h.getDiaSemana(), h));
        model.addAttribute("porDia", porDia);
        model.addAttribute("nomesDias", List.of("", "Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira",
                "Sexta-feira", "Sábado", "Domingo"));
        return "sindico/regras";
    }

    @PostMapping("/regras")
    public String salvarRegras(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam int prazoMaximo,
                               HttpServletRequest request, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        Map<Integer, Intervalo> porDia = new LinkedHashMap<>();
        for (int d = 1; d <= 7; d++) {
            boolean ativo = request.getParameter("ativo" + d) != null;
            String ini = request.getParameter("inicio" + d);
            String fim = request.getParameter("fim" + d);
            porDia.put(d, ativo ? new Intervalo(hora(ini), hora(fim)) : null);
        }
        return Acoes.executar(ra, "/sindico/regras", "Regras do condomínio atualizadas.",
                () -> condominio.atualizarRegras(eu.getCondominio(), porDia, prazoMaximo));
    }

    @GetMapping("/historico")
    public String historico(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(required = false) Long unidade,
                            Model model) {
        Condominio c = condominioDe(logado, model);
        model.addAttribute("unidades", condominio.unidades(c));
        Unidade escolhida = unidade == null ? null : unidades.findById(unidade)
                .filter(u -> u.getBloco().getCondominio().getId().equals(c.getId())).orElse(null);
        model.addAttribute("unidade", escolhida);
        model.addAttribute("itens", escolhida == null ? List.of() : consultas.historicoDaUnidade(escolhida));
        return "sindico/historico";
    }

    private Condominio condominioDe(UsuarioLogado logado, Model model) {
        Condominio c = usuarioAtual.de(logado).getCondominio();
        model.addAttribute("cadastrosPendentes", cadastros.contarPendentes(c));
        model.addAttribute("totalUnidades", condominio.totalUnidades(c));
        return c;
    }

    /** Ex.: "seg. a sex., 08:00 às 17:00; sáb., 08:00 às 12:00" (dias seguidos com o mesmo horário são agrupados). */
    private static String resumoRegimento(Condominio c) {
        List<String> partes = new java.util.ArrayList<>();
        List<HorarioPermitido> hs = c.getHorarios();
        int i = 0;
        while (i < hs.size()) {
            int j = i;
            while (j + 1 < hs.size() && hs.get(j + 1).getDiaSemana() == hs.get(j).getDiaSemana() + 1
                    && hs.get(j + 1).getHoraInicio().equals(hs.get(i).getHoraInicio())
                    && hs.get(j + 1).getHoraFim().equals(hs.get(i).getHoraFim())) {
                j++;
            }
            String dias = abreviar(hs.get(i)) + (j > i ? " a " + abreviar(hs.get(j)) : "");
            partes.add(dias + ", " + hs.get(i).getHoraInicio() + " às " + hs.get(i).getHoraFim());
            i = j + 1;
        }
        return String.join("; ", partes);
    }

    private static String abreviar(HorarioPermitido h) {
        return h.getNomeDia().substring(0, 3).toLowerCase() + ".";
    }

    private static LocalTime hora(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : LocalTime.parse(valor);
        } catch (Exception e) {
            return null;
        }
    }
}
