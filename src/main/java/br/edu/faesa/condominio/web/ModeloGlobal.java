package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.Formatos;
import br.edu.faesa.condominio.service.NotificacaoService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Dados usados pelo layout de todas as telas: usuário atual, notificações não lidas e modo demonstração. */
@ControllerAdvice
public class ModeloGlobal {

    private final UsuarioAtual usuarioAtual;
    private final NotificacaoService notificacoes;
    private final Clock clock;
    private final boolean demo;

    public ModeloGlobal(UsuarioAtual usuarioAtual, NotificacaoService notificacoes, Clock clock,
                        @Value("${app.demo.ativo:false}") boolean demo) {
        this.usuarioAtual = usuarioAtual;
        this.notificacoes = notificacoes;
        this.clock = clock;
        this.demo = demo;
    }

    @ModelAttribute
    public void preencher(Model model, @AuthenticationPrincipal UsuarioLogado logado) {
        model.addAttribute("demo", demo);
        LocalDateTime agora = LocalDateTime.now(clock);
        model.addAttribute("agora", agora);
        String extenso = agora.format(DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Formatos.PT_BR));
        model.addAttribute("hojeExtenso", Character.toUpperCase(extenso.charAt(0)) + extenso.substring(1));
        if (logado != null) {
            Usuario eu = usuarioAtual.de(logado);
            model.addAttribute("eu", eu);
            model.addAttribute("naoLidas", notificacoes.naoLidas(eu));
            if (eu.getPerfil() == Perfil.PRESTADOR) {
                model.addAttribute("prestador", usuarioAtual.prestador(logado));
            }
        }
    }
}
