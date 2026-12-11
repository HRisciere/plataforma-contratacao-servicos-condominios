package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.ArquivoService;
import br.edu.faesa.condominio.service.NotificacaoService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Notificações (RF15) e fotos dos serviços concluídos, comuns a todos os perfis autenticados. */
@Controller
public class GeralController {

    private final UsuarioAtual usuarioAtual;
    private final NotificacaoService notificacoes;
    private final ArquivoService arquivos;

    public GeralController(UsuarioAtual usuarioAtual, NotificacaoService notificacoes, ArquivoService arquivos) {
        this.usuarioAtual = usuarioAtual;
        this.notificacoes = notificacoes;
        this.arquivos = arquivos;
    }

    @GetMapping("/notificacoes")
    public String notificacoes(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Usuario eu = usuarioAtual.de(logado);
        model.addAttribute("notificacoes", notificacoes.recentes(eu));
        notificacoes.marcarTodasComoLidas(eu);
        return "notificacoes";
    }

    @GetMapping("/arquivos/{nome}")
    public ResponseEntity<Resource> arquivo(@PathVariable String nome) {
        Path caminho = arquivos.caminho(nome);
        if (caminho == null || !Files.isReadable(caminho)) {
            return ResponseEntity.notFound().build();
        }
        MediaType tipo = MediaTypeFactory.getMediaType(nome).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(tipo).body(new FileSystemResource(caminho));
    }
}
