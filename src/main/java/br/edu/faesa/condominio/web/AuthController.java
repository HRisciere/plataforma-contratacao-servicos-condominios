package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.config.DadosDemonstracao;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.security.SecurityConfig;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.CadastroService;
import br.edu.faesa.condominio.service.CadastroService.DadosConta;
import br.edu.faesa.condominio.service.CondominioService;
import br.edu.faesa.condominio.service.RegraNegocioException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Login (RF01) e solicitação de cadastro de moradores e prestadores (RF02). */
@Controller
public class AuthController {

    /** Contas exibidas na tela de login no modo demonstração. */
    public record ContaDemo(String perfil, String nome, String email) {
    }

    private static final List<ContaDemo> CONTAS_DEMO = List.of(
            new ContaDemo("Morador", "Ana Souza (A-101)", "ana@demo.test"),
            new ContaDemo("Síndico", "Ricardo Almeida", "sindico@demo.test"),
            new ContaDemo("Prestador", "Fernanda Costa (Hidro Reparos)", "fernanda@demo.test"),
            new ContaDemo("Portaria", "José Ferreira", "portaria@demo.test"),
            new ContaDemo("Administrador", "Equipe de suporte", "admin@demo.test"));

    private final CadastroService cadastro;
    private final CondominioService condominio;
    private final CategoriaRepository categorias;
    private final boolean demo;

    public AuthController(CadastroService cadastro, CondominioService condominio, CategoriaRepository categorias,
                          @Value("${app.demo.ativo:false}") boolean demo) {
        this.cadastro = cadastro;
        this.condominio = condominio;
        this.categorias = categorias;
        this.demo = demo;
    }

    @GetMapping("/")
    public String inicio(@AuthenticationPrincipal UsuarioLogado logado) {
        return logado == null ? "redirect:/login" : "redirect:" + SecurityConfig.areaDoPerfil(logado.getPerfil());
    }

    @GetMapping("/login")
    public String login(Model model, @AuthenticationPrincipal UsuarioLogado logado) {
        if (logado != null) {
            return "redirect:" + SecurityConfig.areaDoPerfil(logado.getPerfil());
        }
        if (demo) {
            model.addAttribute("contasDemo", CONTAS_DEMO);
            model.addAttribute("senhaDemo", DadosDemonstracao.SENHA);
        }
        return "login";
    }

    @GetMapping("/cadastro")
    public String cadastro(@RequestParam(defaultValue = "morador") String tipo, Model model) {
        prepararCadastro(tipo, model);
        return "cadastro";
    }

    @PostMapping("/cadastro/morador")
    public String cadastrarMorador(@RequestParam String nome, @RequestParam String email,
                                   @RequestParam(required = false) String telefone,
                                   @RequestParam(required = false) Long unidadeId,
                                   @RequestParam String senha, @RequestParam String confirmacao,
                                   @RequestParam(defaultValue = "false") boolean consentimento, Model model) {
        try {
            cadastro.solicitarMorador(new DadosConta(nome, email, telefone, senha, confirmacao, consentimento), unidadeId);
            return "redirect:/login?cadastrado";
        } catch (RegraNegocioException e) {
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("nome", nome);
            model.addAttribute("email", email);
            model.addAttribute("telefone", telefone);
            model.addAttribute("unidadeId", unidadeId);
            prepararCadastro("morador", model);
            return "cadastro";
        }
    }

    @PostMapping("/cadastro/prestador")
    public String cadastrarPrestador(@RequestParam String nome, @RequestParam String email,
                                     @RequestParam(required = false) String telefone,
                                     @RequestParam(required = false) String documento,
                                     @RequestParam(required = false) String nomeFantasia,
                                     @RequestParam(required = false) List<Long> categoriaIds,
                                     @RequestParam String senha, @RequestParam String confirmacao,
                                     @RequestParam(defaultValue = "false") boolean consentimento, Model model) {
        try {
            cadastro.solicitarPrestador(new DadosConta(nome, email, telefone, senha, confirmacao, consentimento),
                    documento, nomeFantasia, categoriaIds);
            return "redirect:/login?cadastrado";
        } catch (RegraNegocioException e) {
            model.addAttribute("erro", e.getMessage());
            model.addAttribute("nome", nome);
            model.addAttribute("email", email);
            model.addAttribute("telefone", telefone);
            model.addAttribute("documento", documento);
            model.addAttribute("nomeFantasia", nomeFantasia);
            model.addAttribute("categoriaIds", categoriaIds == null ? List.of() : categoriaIds);
            prepararCadastro("prestador", model);
            return "cadastro";
        }
    }

    private void prepararCadastro(String tipo, Model model) {
        model.addAttribute("tipo", "prestador".equals(tipo) ? "prestador" : "morador");
        var c = condominio.principal();
        model.addAttribute("nomeCondominio", c.getNome());
        model.addAttribute("blocos", condominio.blocos(c));
        model.addAttribute("unidades", condominio.unidades(c));
        model.addAttribute("categorias", categorias.findByAtivaTrueOrderByNome());
        if (!model.containsAttribute("categoriaIds")) {
            model.addAttribute("categoriaIds", List.of());
        }
    }
}
