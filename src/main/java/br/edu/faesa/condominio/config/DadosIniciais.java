package br.edu.faesa.condominio.config;

import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.HorarioPermitido;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.CondominioRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Perfil mysql: na primeira execução, com o banco vazio, cria o condomínio, as categorias e um
 * administrador. O administrador cadastra depois os blocos, o síndico e a portaria.
 */
@Component
@Profile("!demo")
public class DadosIniciais implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosIniciais.class);

    private final CondominioRepository condominios;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public DadosIniciais(CondominioRepository condominios, CategoriaRepository categorias, UsuarioRepository usuarios,
                         PasswordEncoder encoder, Clock clock) {
        this.condominios = condominios;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (condominios.count() > 0) {
            return;
        }
        for (String nome : List.of("Elétrica", "Hidráulica", "Pintura", "Montagem de móveis", "Ar-condicionado")) {
            categorias.save(new Categoria(nome));
        }
        Condominio c = new Condominio("Meu condomínio");
        for (int dia = 1; dia <= 5; dia++) {
            c.getHorarios().add(new HorarioPermitido(c, dia, LocalTime.of(8, 0), LocalTime.of(17, 0)));
        }
        c.getHorarios().add(new HorarioPermitido(c, 6, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        condominios.save(c);

        Usuario admin = new Usuario();
        admin.setNome("Administrador");
        admin.setEmail("admin@condominio.local");
        admin.setSenhaHash(encoder.encode("admin12345"));
        admin.setPerfil(Perfil.ADMIN);
        admin.setSituacao(SituacaoCadastro.ATIVO);
        admin.setCriadoEm(LocalDateTime.now(clock).withNano(0));
        usuarios.save(admin);
        log.warn("Primeira execução: administrador criado (admin@condominio.local / admin12345). Troque a senha.");
    }
}
