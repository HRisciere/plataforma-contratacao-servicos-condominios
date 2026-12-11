package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Notificacao;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.NotificacaoRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RF15: avisa os envolvidos na plataforma e por e-mail a cada mudança de situação. Sem servidor SMTP
 * configurado (caso do perfil demo), o e-mail é apenas registrado no log da aplicação.
 */
@Service
public class NotificacaoService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);

    private final NotificacaoRepository notificacoes;
    private final UsuarioRepository usuarios;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final Clock clock;
    private final boolean emailAtivo;

    public NotificacaoService(NotificacaoRepository notificacoes, UsuarioRepository usuarios,
                              ObjectProvider<JavaMailSender> mailSender, Clock clock,
                              @Value("${app.notificacoes.email:false}") boolean emailAtivo) {
        this.notificacoes = notificacoes;
        this.usuarios = usuarios;
        this.mailSender = mailSender;
        this.clock = clock;
        this.emailAtivo = emailAtivo;
    }

    @Transactional
    public void notificar(Usuario destino, Solicitacao solicitacao, String mensagem) {
        Notificacao n = new Notificacao();
        n.setUsuario(destino);
        n.setSolicitacao(solicitacao);
        n.setMensagem(mensagem.length() > 255 ? mensagem.substring(0, 252) + "..." : mensagem);
        n.setCriadaEm(LocalDateTime.now(clock));
        notificacoes.save(n);
        enviarEmail(destino, mensagem);
    }

    /** Notifica todos os usuários ativos de um perfil no condomínio (ex.: síndico, portaria). */
    @Transactional
    public void notificarPerfil(Condominio condominio, Perfil perfil, Solicitacao solicitacao, String mensagem) {
        for (Usuario u : usuarios.findByCondominioAndPerfilAndSituacao(condominio, perfil, SituacaoCadastro.ATIVO)) {
            notificar(u, solicitacao, mensagem);
        }
    }

    @Transactional(readOnly = true)
    public List<Notificacao> recentes(Usuario usuario) {
        return notificacoes.findByUsuarioOrderByCriadaEmDescIdDesc(usuario, Limit.of(50));
    }

    @Transactional(readOnly = true)
    public long naoLidas(Usuario usuario) {
        return notificacoes.countByUsuarioAndLidaFalse(usuario);
    }

    @Transactional
    public void marcarTodasComoLidas(Usuario usuario) {
        notificacoes.marcarTodasComoLidas(usuario);
    }

    private void enviarEmail(Usuario destino, String mensagem) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (emailAtivo && sender != null) {
            try {
                SimpleMailMessage email = new SimpleMailMessage();
                email.setTo(destino.getEmail());
                email.setSubject("Plataforma de serviços do condomínio");
                email.setText(mensagem);
                sender.send(email);
                return;
            } catch (Exception e) {
                log.warn("Falha ao enviar e-mail para {}: {}", destino.getEmail(), e.getMessage());
            }
        }
        log.info("[e-mail] Para {}: {}", destino.getEmail(), mensagem);
    }
}
