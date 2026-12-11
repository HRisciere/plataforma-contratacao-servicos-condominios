package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.AcessoService;
import br.edu.faesa.condominio.service.AcessoService.Validacao;
import br.edu.faesa.condominio.service.CondominioService;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Portaria: conferência do código, entrada e saída de prestadores (RF16, RF17, RN07, RN08). */
@Controller
@RequestMapping("/portaria")
public class PortariaController {

    private final UsuarioAtual usuarioAtual;
    private final AcessoService acessos;
    private final CondominioService condominio;
    private final Clock clock;

    public PortariaController(UsuarioAtual usuarioAtual, AcessoService acessos, CondominioService condominio, Clock clock) {
        this.usuarioAtual = usuarioAtual;
        this.acessos = acessos;
        this.condominio = condominio;
        this.clock = clock;
    }

    @GetMapping
    public String controle(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = usuarioAtual.de(logado).getCondominio();
        model.addAttribute("vigentes", acessos.vigentesHoje(c));
        model.addAttribute("ultimos", acessos.ultimos(c, 6));
        model.addAttribute("horarios", c.getHorarios());
        model.addAttribute("totalUnidades", condominio.totalUnidades(c));
        model.addAttribute("hoje", LocalDate.now(clock));
        return "portaria/controle";
    }

    @PostMapping("/validar")
    public String validar(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(required = false) String codigo,
                          RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        Validacao v = acessos.validar(codigo, eu);
        if (v.valida()) {
            ra.addFlashAttribute("conferir", v.autorizacao().getId());
            ra.addFlashAttribute("info", v.mensagem());
        } else {
            ra.addFlashAttribute("erro", v.mensagem());
        }
        return "redirect:/portaria";
    }

    @PostMapping("/autorizacoes/{id}/entrada")
    public String entrada(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/portaria", "Entrada registrada.", () -> acessos.registrarEntrada(id, eu));
    }

    @PostMapping("/autorizacoes/{id}/saida")
    public String saida(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/portaria", "Saída registrada.", () -> acessos.registrarSaida(id, eu));
    }

    @GetMapping("/registros")
    public String registros(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Condominio c = usuarioAtual.de(logado).getCondominio();
        LocalDate hoje = LocalDate.now(clock);
        model.addAttribute("registros", acessos.doPeriodo(c, hoje.minusDays(6), hoje));
        model.addAttribute("totalUnidades", condominio.totalUnidades(c));
        return "portaria/registros";
    }
}
