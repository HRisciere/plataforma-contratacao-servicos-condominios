package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.repository.AvaliacaoRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.AcessoService;
import br.edu.faesa.condominio.service.ArquivoService;
import br.edu.faesa.condominio.service.ConsultaService;
import br.edu.faesa.condominio.service.RegraNegocioException;
import br.edu.faesa.condominio.service.SolicitacaoService;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Área do prestador: responder solicitações, agenda e conclusão do serviço (RF13, RF14, RF18). */
@Controller
@RequestMapping("/prestador")
public class PrestadorController {

    private final UsuarioAtual usuarioAtual;
    private final SolicitacaoService solicitacoes;
    private final ConsultaService consultas;
    private final AcessoService acessos;
    private final ArquivoService arquivos;
    private final AvaliacaoRepository avaliacoes;

    public PrestadorController(UsuarioAtual usuarioAtual, SolicitacaoService solicitacoes, ConsultaService consultas,
                               AcessoService acessos, ArquivoService arquivos, AvaliacaoRepository avaliacoes) {
        this.usuarioAtual = usuarioAtual;
        this.solicitacoes = solicitacoes;
        this.consultas = consultas;
        this.acessos = acessos;
        this.arquivos = arquivos;
        this.avaliacoes = avaliacoes;
    }

    @GetMapping
    public String painel(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Prestador p = usuarioAtual.prestador(logado);
        model.addAttribute("prestador", p);
        model.addAttribute("aguardando", consultas.doPrestador(p, EnumSet.of(StatusSolicitacao.APROVADA), false));
        model.addAttribute("agenda", consultas.doPrestador(p,
                EnumSet.of(StatusSolicitacao.ACEITA, StatusSolicitacao.EM_EXECUCAO), false));
        model.addAttribute("concluidas", consultas.doPrestador(p,
                EnumSet.of(StatusSolicitacao.CONCLUIDA, StatusSolicitacao.FINALIZADA), true).stream().limit(5).toList());
        return "prestador/solicitacoes";
    }

    @PostMapping("/solicitacoes/{id}/aceitar")
    public String aceitar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Prestador p = usuarioAtual.prestador(logado);
        return Acoes.executar(ra, "/prestador", "Solicitação #" + id + " aceita. A portaria já pode liberar sua entrada.",
                () -> solicitacoes.aceitar(id, p));
    }

    @PostMapping("/solicitacoes/{id}/recusar")
    public String recusar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, RedirectAttributes ra) {
        Prestador p = usuarioAtual.prestador(logado);
        return Acoes.executar(ra, "/prestador", "Solicitação #" + id + " recusada.",
                () -> solicitacoes.recusarPeloPrestador(id, p));
    }

    @GetMapping("/solicitacoes/{id}/concluir")
    public String concluir(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id, Model model) {
        Prestador p = usuarioAtual.prestador(logado);
        Solicitacao s = doPrestador(id, p);
        var autorizacao = solicitacoes.autorizacaoAtual(s);
        model.addAttribute("s", s);
        model.addAttribute("autorizacao", autorizacao);
        model.addAttribute("registros", autorizacao == null ? List.of() : acessos.daAutorizacao(autorizacao));
        model.addAttribute("garantias", List.of(0, 30, 60, 90, 180, 365));
        return "prestador/concluir";
    }

    @PostMapping("/solicitacoes/{id}/concluir")
    public String concluirPost(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                               @RequestParam(required = false) String descricaoExecucao,
                               @RequestParam(required = false) BigDecimal valor,
                               @RequestParam(defaultValue = "0") int garantiaDias,
                               @RequestParam(required = false) MultipartFile foto, RedirectAttributes ra) {
        Prestador p = usuarioAtual.prestador(logado);
        try {
            String nomeFoto = arquivos.salvarImagem(foto);
            solicitacoes.concluir(id, p, descricaoExecucao, valor, garantiaDias, nomeFoto);
            ra.addFlashAttribute("sucesso", "Conclusão registrada. O morador foi notificado para confirmar.");
            return "redirect:/prestador";
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
            return "redirect:/prestador/solicitacoes/" + id + "/concluir";
        }
    }

    @GetMapping("/avaliacoes")
    public String avaliacoes(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Prestador p = usuarioAtual.prestador(logado);
        model.addAttribute("prestador", p);
        model.addAttribute("avaliacoes", avaliacoes.findBySolicitacaoPrestadorOrderByCriadaEmDesc(p));
        return "prestador/avaliacoes";
    }

    private Solicitacao doPrestador(Long id, Prestador p) {
        Solicitacao s = solicitacoes.buscar(id);
        if (!s.getPrestador().getId().equals(p.getId())) {
            throw new RegraNegocioException("Solicitação não encontrada.");
        }
        return s;
    }
}
