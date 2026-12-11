package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.CondominioRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Solicitação de cadastro de moradores e prestadores (RF02) e aprovação pelo síndico (RF03, RN01). */
@Service
@Transactional
public class CadastroService {

    public static final int SENHA_MINIMA = 8;

    private final UsuarioRepository usuarios;
    private final PrestadorRepository prestadores;
    private final UnidadeRepository unidades;
    private final CategoriaRepository categorias;
    private final CondominioRepository condominios;
    private final NotificacaoService notificacoes;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public CadastroService(UsuarioRepository usuarios, PrestadorRepository prestadores, UnidadeRepository unidades,
                           CategoriaRepository categorias, CondominioRepository condominios,
                           NotificacaoService notificacoes, PasswordEncoder encoder, Clock clock) {
        this.usuarios = usuarios;
        this.prestadores = prestadores;
        this.unidades = unidades;
        this.categorias = categorias;
        this.condominios = condominios;
        this.notificacoes = notificacoes;
        this.encoder = encoder;
        this.clock = clock;
    }

    /** Dados comuns aos dois tipos de cadastro. */
    public record DadosConta(String nome, String email, String telefone, String senha, String confirmacao,
                             boolean consentimentoLgpd) {
    }

    public Usuario solicitarMorador(DadosConta dados, Long unidadeId) {
        Unidade unidade = unidadeId == null ? null : unidades.findById(unidadeId).orElse(null);
        if (unidade == null) {
            throw new RegraNegocioException("Escolha o bloco e a unidade.");
        }
        Usuario u = novaConta(dados, Perfil.MORADOR, unidade.getBloco().getCondominio());
        u.setUnidade(unidade);
        usuarios.save(u);
        avisarSindico(u, "Novo cadastro de morador aguardando aprovação: " + u.getNome() + " (" + unidade.getRotulo() + ").");
        return u;
    }

    public Usuario solicitarPrestador(DadosConta dados, String documento, String nomeFantasia, List<Long> categoriaIds) {
        String doc = documento == null ? "" : documento.replaceAll("\\D", "");
        if (doc.length() != 11 && doc.length() != 14) {
            throw new RegraNegocioException("Informe um CPF (11 dígitos) ou CNPJ (14 dígitos).");
        }
        Set<Categoria> escolhidas = new LinkedHashSet<>(categoriaIds == null ? List.of() : categorias.findAllById(categoriaIds));
        escolhidas.removeIf(c -> !c.isAtiva());
        if (escolhidas.isEmpty()) {
            throw new RegraNegocioException("Escolha ao menos uma categoria de serviço.");
        }
        // O protótipo atende um condomínio; o cadastro do prestador fica vinculado a ele.
        Condominio condominio = condominios.findAll().stream().findFirst()
                .orElseThrow(() -> new RegraNegocioException("Nenhum condomínio cadastrado."));
        Usuario u = usuarios.save(novaConta(dados, Perfil.PRESTADOR, condominio));
        Prestador p = new Prestador();
        p.setUsuario(u);
        p.setDocumento(doc);
        p.setNomeFantasia(nomeFantasia == null || nomeFantasia.isBlank() ? null : nomeFantasia.trim());
        p.setCategorias(escolhidas);
        prestadores.save(p);
        avisarSindico(u, "Novo cadastro de prestador aguardando aprovação: " + p.getNomeExibicao() + ".");
        return u;
    }

    /** RF03 e RN01: a conta só é ativada após a aprovação do síndico. */
    public void aprovar(Long usuarioId, Usuario sindico) {
        Usuario u = pendenteDoCondominio(usuarioId, sindico);
        u.setSituacao(SituacaoCadastro.ATIVO);
        notificacoes.notificar(u, null, "Seu cadastro foi aprovado pelo síndico. Você já pode acessar a plataforma.");
    }

    public void recusar(Long usuarioId, Usuario sindico) {
        Usuario u = pendenteDoCondominio(usuarioId, sindico);
        u.setSituacao(SituacaoCadastro.RECUSADO);
        notificacoes.notificar(u, null, "Seu cadastro não foi aprovado pelo síndico.");
    }

    @Transactional(readOnly = true)
    public List<Usuario> pendentes(Condominio condominio) {
        return usuarios.findByCondominioAndSituacaoOrderByCriadoEm(condominio, SituacaoCadastro.PENDENTE);
    }

    @Transactional(readOnly = true)
    public long contarPendentes(Condominio condominio) {
        return usuarios.countByCondominioAndSituacao(condominio, SituacaoCadastro.PENDENTE);
    }

    Usuario novaConta(DadosConta d, Perfil perfil, Condominio condominio) {
        if (d.nome() == null || d.nome().isBlank()) {
            throw new RegraNegocioException("Informe o nome completo.");
        }
        String email = d.email() == null ? "" : d.email().trim().toLowerCase();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw new RegraNegocioException("Já existe um cadastro com este e-mail.");
        }
        if (d.senha() == null || d.senha().length() < SENHA_MINIMA) {
            throw new RegraNegocioException("A senha deve ter no mínimo " + SENHA_MINIMA + " caracteres.");
        }
        if (!d.senha().equals(d.confirmacao())) {
            throw new RegraNegocioException("A confirmação da senha não confere.");
        }
        if (!d.consentimentoLgpd()) {
            throw new RegraNegocioException("É preciso concordar com a Política de Privacidade (LGPD).");
        }
        Usuario u = new Usuario();
        u.setNome(d.nome().trim());
        u.setEmail(email);
        u.setTelefone(d.telefone() == null || d.telefone().isBlank() ? null : d.telefone().trim());
        u.setSenhaHash(encoder.encode(d.senha()));
        u.setPerfil(perfil);
        u.setSituacao(SituacaoCadastro.PENDENTE);
        u.setCondominio(condominio);
        u.setCriadoEm(LocalDateTime.now(clock).withNano(0));
        return u;
    }

    private Usuario pendenteDoCondominio(Long usuarioId, Usuario sindico) {
        Usuario u = usuarios.findById(usuarioId).orElse(null);
        if (u == null || u.getCondominio() == null || !u.getCondominio().getId().equals(sindico.getCondominio().getId())) {
            throw new RegraNegocioException("Cadastro não encontrado.");
        }
        if (u.getSituacao() != SituacaoCadastro.PENDENTE) {
            throw new RegraNegocioException("Este cadastro já foi analisado.");
        }
        return u;
    }

    private void avisarSindico(Usuario novo, String mensagem) {
        notificacoes.notificarPerfil(novo.getCondominio(), Perfil.SINDICO, null, mensagem);
    }
}
