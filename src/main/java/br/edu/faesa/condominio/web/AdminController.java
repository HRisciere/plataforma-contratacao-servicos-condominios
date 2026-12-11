package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.CondominioService;
import br.edu.faesa.condominio.service.RegraNegocioException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Área do administrador do sistema: condomínio, blocos e unidades, categorias e usuários (RF04, RF05). */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UsuarioAtual usuarioAtual;
    private final CondominioService condominio;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;

    public AdminController(UsuarioAtual usuarioAtual, CondominioService condominio, CategoriaRepository categorias,
                           UsuarioRepository usuarios) {
        this.usuarioAtual = usuarioAtual;
        this.condominio = condominio;
        this.categorias = categorias;
        this.usuarios = usuarios;
    }

    @GetMapping
    public String painel(Model model) {
        Condominio c = condominio.principal();
        model.addAttribute("c", c);
        Map<String, Long> porBloco = condominio.unidades(c).stream()
                .collect(Collectors.groupingBy(u -> u.getBloco().getNome(), LinkedHashMap::new, Collectors.counting()));
        model.addAttribute("porBloco", porBloco);
        model.addAttribute("totalUnidades", condominio.totalUnidades(c));
        return "admin/painel";
    }

    @PostMapping("/condominio")
    public String salvarCondominio(@RequestParam String nome, @RequestParam(required = false) String endereco,
                                   @RequestParam(required = false) String cnpj, RedirectAttributes ra) {
        return Acoes.executar(ra, "/admin", "Dados do condomínio salvos.",
                () -> condominio.atualizarDados(condominio.principal(), nome, endereco, cnpj));
    }

    @PostMapping("/blocos")
    public String criarBloco(@RequestParam String nome, @RequestParam(defaultValue = "0") int andares,
                             @RequestParam(defaultValue = "0") int aptosPorAndar, RedirectAttributes ra) {
        return Acoes.executar(ra, "/admin", "Bloco " + nome.toUpperCase() + " criado com " + (andares * aptosPorAndar)
                + " unidades.", () -> condominio.criarBloco(condominio.principal(), nome, andares, aptosPorAndar));
    }

    @GetMapping("/categorias")
    public String categorias(Model model) {
        model.addAttribute("categorias", categorias.findAllByOrderByNome());
        return "admin/categorias";
    }

    @PostMapping("/categorias")
    public String criarCategoria(@RequestParam String nome, RedirectAttributes ra) {
        return Acoes.executar(ra, "/admin/categorias", "Categoria criada.", () -> condominio.criarCategoria(nome));
    }

    @PostMapping("/categorias/{id}/alternar")
    public String alternarCategoria(@PathVariable Long id, RedirectAttributes ra) {
        return Acoes.executar(ra, "/admin/categorias", "Categoria atualizada.", () -> condominio.alternarCategoria(id));
    }

    @GetMapping("/usuarios")
    public String usuarios(Model model) {
        model.addAttribute("usuarios", usuarios.findAllByOrderByPerfilAscNomeAsc());
        model.addAttribute("perfisCriaveis", List.of(Perfil.SINDICO, Perfil.PORTARIA, Perfil.ADMIN));
        model.addAttribute("situacoes", SituacaoCadastro.values());
        return "admin/usuarios";
    }

    @PostMapping("/usuarios")
    public String criarUsuario(@RequestParam Perfil perfil, @RequestParam String nome, @RequestParam String email,
                               @RequestParam String senha, RedirectAttributes ra) {
        return Acoes.executar(ra, "/admin/usuarios", "Usuário criado.",
                () -> condominio.criarUsuario(condominio.principal(), perfil, nome, email, senha));
    }

    @PostMapping("/usuarios/{id}/situacao")
    public String situacao(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable Long id,
                           @RequestParam SituacaoCadastro situacao, RedirectAttributes ra) {
        Usuario eu = usuarioAtual.de(logado);
        return Acoes.executar(ra, "/admin/usuarios", "Situação atualizada.",
                () -> condominio.alterarSituacao(id, situacao, eu));
    }

    @PostMapping("/usuarios/{id}/senha")
    public String redefinirSenha(@PathVariable Long id, RedirectAttributes ra) {
        try {
            String provisoria = condominio.redefinirSenha(id);
            ra.addFlashAttribute("sucesso", "Senha provisória gerada: " + provisoria + " (informe ao usuário).");
        } catch (RegraNegocioException e) {
            ra.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/admin/usuarios";
    }
}
