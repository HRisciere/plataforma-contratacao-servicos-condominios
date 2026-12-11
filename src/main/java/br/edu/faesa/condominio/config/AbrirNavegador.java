package br.edu.faesa.condominio.config;

import java.awt.Desktop;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Abre o navegador na tela de login quando a aplicação termina de iniciar (perfil demo). */
@Component
public class AbrirNavegador {

    private static final Logger log = LoggerFactory.getLogger(AbrirNavegador.class);

    @Value("${app.abrir-navegador:false}")
    private boolean abrir;

    @Value("${server.port:8080}")
    private int porta;

    @EventListener(ApplicationReadyEvent.class)
    public void aoIniciar() {
        String url = "http://localhost:" + porta + "/login";
        log.info("Plataforma pronta. Acesse {}", url);
        if (!abrir) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception e) {
            log.info("Não foi possível abrir o navegador automaticamente; abra {} manualmente.", url);
        }
    }
}
