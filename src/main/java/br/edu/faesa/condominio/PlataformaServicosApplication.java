package br.edu.faesa.condominio;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

@SpringBootApplication
public class PlataformaServicosApplication {

    public static void main(String[] args) {
        // headless(false) permite abrir o navegador automaticamente no perfil demo.
        new SpringApplicationBuilder(PlataformaServicosApplication.class).headless(false).run(args);
    }
}
