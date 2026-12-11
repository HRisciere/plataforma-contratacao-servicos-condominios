package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Enums.FormaPagamento;
import br.edu.faesa.condominio.domain.Enums.Periodo;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.ConsultaService;
import br.edu.faesa.condominio.service.PrestadorService;
import br.edu.faesa.condominio.service.RegraNegocioException;
import br.edu.faesa.condominio.service.SolicitacaoService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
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

/** Área do morador: solicitar, acompanhar, cancelar, confirmar, pagar e avaliar (RF07 a RF10, RF19, RF20, RF22). */
@Controller
@RequestMapping("/morador")
public class MoradorController {

    private final UsuarioAtual usuarioAtual;
    private final SolicitacaoService solicitacoes;
    private final PrestadorService prestadores;
    private final ConsultaService consultas;
    private final CategoriaRepository categorias;
    private final Clock clock;

    public MoradorController(UsuarioAtual usuarioAtual, SolicitacaoService solicitacoes, PrestadorService prestadores,
                             ConsultaService consultas, CategoriaRepository categorias, Clock clock) {
        this.usuarioAtual = usuarioAtual;
        this.solicitacoes = solicitacoes;
        this.prestadores = prestadores;
        this.consultas = consultas;
        this.categorias = categorias;
        this.clock = clock;
    }

    @GetMapping
    public String minhas(@AuthenticationPrincipal UsuarioLogado logado,
                         @RequestParam(defaultValue = "todas") String filtro, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        model.addAttribute("itens", consultas.doMorador(eu, filtro));
        model.addAttribute("filtro", filtro);
        model.addAttribute("statusCancelaveis", java.util.EnumSet.of(StatusSolicitacao.PENDENTE,
                StatusSolicitacao.APROVADA, StatusSolicitacao.ACEITA, StatusSolicitacao.RECUSADA_PRESTADOR));
        return "morador/solicitacoes";
    }

    @GetMapping("/nova")
    public String nova(@AuthenticationPrincipal UsuarioLogado logado,
                       @RequestParam(required = false) Long categoria, Model model) {
        prepararNova(usuarioAtual.de(logado), categoria, model);
        model.addAttribute("dataDesejada", LocalDate.now(clock).plusDays(1));
        model.addAttribute("periodo", Periodo.MANHA);
        return "morador/nova";
    }

    @PostMapping("/solicitacoes")
    public String criar(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam(required = false) Long categoriaId,
                        @RequestParam(required = false) Long prestadorId, @RequestParam(required = false) String descricao,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataDesejada,
                        @RequestParam(required = false) Periodo periodo, Model model, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        try {
            Solicitacao s = solicitacoes.criar(eu, categoriaId, prestadorId, descricao, dataDesejada, periodo);
            ra.addFlashAttribute("sucesso", "Solicitação #" + s.getId() + " enviada para aprovação do síndico.");
            return "redirect:/morador";
        } catch (RegraNegocioException e) {
            model.addAttribute("erro", e.getMessage());
            prepararNova(eu, categoriaId, model);
            model.addAttribute("prestadorId", prestadorId);
            model.addAttribute("descricao", descricao);
            model.addAttribute("dataDesejada", dataDesejada);
            model.addAttribute("periodo", periodo == null ? Periodo.MANHA : periodo);
            return "morador/nova";
        }
    }

    @PostMapping("/solicitacoes/{id}/cancelar")
    public String cancelar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/morador", "Solicitação #" + id + " cancelada.", () -> solicitacoes.cancelar(id, eu));
    }

    @GetMapping("/solicitacoes/{id}/outro-prestador")
    public String outroPrestador(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        Solicitacao s = doMorador(id, eu);
        model.addAttribute("s", s);
        model.addAttribute("prestadores", prestadores.aptos(eu.getCondominio(), s.getCategoria()).stream()
                .filter(p -> !p.getId().equals(s.getPrestador().getId())).toList());
        return "morador/outro-prestador";
    }

    @PostMapping("/solicitacoes/{id}/outro-prestador")
    public String indicarOutro(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                               @RequestParam(required = false) Long prestadorId, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/morador", "Novo prestador indicado. A solicitação #" + id
                + " voltou para a análise do síndico.", () -> solicitacoes.indicarOutroPrestador(id, eu, prestadorId));
    }

    @GetMapping("/solicitacoes/{id}/confirmar")
    public String confirmar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        model.addAttribute("s", doMorador(id, eu));
        model.addAttribute("formas", FormaPagamento.values());
        return "morador/confirmar";
    }

    @PostMapping("/solicitacoes/{id}/confirmar")
    public String confirmarPost(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                                @RequestParam(required = false) FormaPagamento forma,
                                @RequestParam(required = false) BigDecimal valor, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        try {
            solicitacoes.confirmarConclusao(id, eu, forma, valor);
            ra.addFlashAttribute("sucesso", "Conclusão confirmada e pagamento registrado. Avalie o serviço.");
            return "redirect:/morador/solicitacoes/" + id + "/avaliar";
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
            return "redirect:/morador/solicitacoes/" + id + "/confirmar";
        }
    }

    @GetMapping("/solicitacoes/{id}/avaliar")
    public String avaliar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        model.addAttribute("s", doMorador(id, eu));
        return "morador/avaliar";
    }

    @PostMapping("/solicitacoes/{id}/avaliar")
    public String avaliarPost(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                              @RequestParam(defaultValue = "0") int nota,
                              @RequestParam(required = false) String comentario, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        try {
            solicitacoes.avaliar(id, eu, nota, comentario);
            ra.addFlashAttribute("sucesso", "Obrigado pela avaliação!");
            return "redirect:/morador";
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
            return "redirect:/morador/solicitacoes/" + id + "/avaliar";
        }
    }

    @GetMapping("/historico")
    public String historico(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        model.addAttribute("itens", consultas.historicoDaUnidade(eu.getUnidade()));
        return "morador/historico";
    }

    private void prepararNova(Usuario eu, Long categoriaId, Model model) {
        var lista = categorias.findByAtivaTrueOrderByNome();
        Categoria escolhida = categoriaId == null ? null
                : lista.stream().filter(c -> c.getId().equals(categoriaId)).findFirst().orElse(null);
        model.addAttribute("categorias", lista);
        model.addAttribute("categoria", escolhida);
        model.addAttribute("prestadores", escolhida == null ? java.util.List.of()
                : prestadores.aptos(eu.getCondominio(), escolhida));
        model.addAttribute("periodos", Periodo.values());
        model.addAttribute("hoje", LocalDate.now(clock));
    }

    private Solicitacao doMorador(Long id, Usuario eu) {
        Solicitacao s = solicitacoes.buscar(id);
        if (!s.getMorador().getId().equals(eu.getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        return s;
    }
}
