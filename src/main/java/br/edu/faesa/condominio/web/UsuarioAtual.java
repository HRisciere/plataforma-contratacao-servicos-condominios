package br.edu.faesa.condominio.web;

import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import org.springframework.stereotype.Component;

/** Carrega a entidade do usuário autenticado a cada requisição. */
@Component
public class UsuarioAtual {

    private final UsuarioRepository usuarios;
    private final PrestadorRepository prestadores;

    public UsuarioAtual(UsuarioRepository usuarios, PrestadorRepository prestadores) {
        this.usuarios = usuarios;
        this.prestadores = prestadores;
    }

    public Usuario de(UsuarioLogado logado) {
        return usuarios.findById(logado.getId()).orElseThrow();
    }

    public Prestador prestador(UsuarioLogado logado) {
        return prestadores.findById(logado.getId()).orElseThrow();
    }
}
