package br.edu.faesa.condominio.service;

import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.HorarioPermitido;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.BlocoRepository;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.CondominioRepository;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras do condomínio (RF06) e cadastros do administrador (RF04, RF05). */
@Service
@Transactional
public class CondominioService {

    private final CondominioRepository condominios;
    private final BlocoRepository blocos;
    private final UnidadeRepository unidades;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final CadastroService cadastro;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public CondominioService(CondominioRepository condominios, BlocoRepository blocos, UnidadeRepository unidades,
                             CategoriaRepository categorias, UsuarioRepository usuarios, CadastroService cadastro,
                             PasswordEncoder encoder, Clock clock) {
        this.condominios = condominios;
        this.blocos = blocos;
        this.unidades = unidades;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.cadastro = cadastro;
        this.encoder = encoder;
        this.clock = clock;
    }

    /** Intervalo permitido em um dia da semana; nulo quando não há serviços nesse dia. */
    public record Intervalo(LocalTime inicio, LocalTime fim) {
    }

    // ---------------------------------------------------------------- síndico (RF06)

    public void atualizarRegras(Condominio c, Map<Integer, Intervalo> porDia, int prazoMaximo) {
        if (prazoMaximo < 1 || prazoMaximo > 90) {
            throw new RegraNegocioException("O prazo máximo deve ser de 1 a 90 dias.");
        }
        for (Map.Entry<Integer, Intervalo> e : porDia.entrySet()) {
            Intervalo i = e.getValue();
            if (i != null && (i.inicio() == null || i.fim() == null || !i.inicio().isBefore(i.fim()))) {
                throw new RegraNegocioException("Em cada dia, o horário inicial deve ser anterior ao final.");
            }
        }
        c.getHorarios().clear();
        condominios.flush();
        porDia.forEach((dia, i) -> {
            if (i != null) {
                c.getHorarios().add(new HorarioPermitido(c, dia, i.inicio(), i.fim()));
            }
        });
        c.setPrazoMaxAutorizacaoDias(prazoMaximo);
    }

    // ---------------------------------------------------------------- administrador (RF04, RF05)

    public void atualizarDados(Condominio c, String nome, String endereco, String cnpj) {
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Informe o nome do condomínio.");
        }
        c.setNome(nome.trim());
        c.setEndereco(endereco == null || endereco.isBlank() ? null : endereco.trim());
        String doc = cnpj == null ? "" : cnpj.replaceAll("\\D", "");
        if (!doc.isEmpty() && doc.length() != 14) {
            throw new RegraNegocioException("O CNPJ deve ter 14 dígitos.");
        }
        c.setCnpj(doc.isEmpty() ? null : doc);
    }

    /** Cria um bloco com as unidades numeradas por andar (ex.: 8 andares x 4 aptos = 101 a 804). */
    public Bloco criarBloco(Condominio c, String nome, int andares, int aptosPorAndar) {
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Informe o nome do bloco.");
        }
        if (blocos.existsByCondominioAndNomeIgnoreCase(c, nome.trim())) {
            throw new RegraNegocioException("Já existe um bloco com este nome.");
        }
        if (andares < 1 || andares > 60 || aptosPorAndar < 1 || aptosPorAndar > 20) {
            throw new RegraNegocioException("Informe de 1 a 60 andares e de 1 a 20 apartamentos por andar.");
        }
        Bloco b = blocos.save(new Bloco(c, nome.trim().toUpperCase()));
        for (int andar = 1; andar <= andares; andar++) {
            for (int apto = 1; apto <= aptosPorAndar; apto++) {
                unidades.save(new Unidade(b, String.format("%d%02d", andar, apto)));
            }
        }
        return b;
    }

    public void criarCategoria(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Informe o nome da categoria.");
        }
        if (categorias.existsByNomeIgnoreCase(nome.trim())) {
            throw new RegraNegocioException("Esta categoria já existe.");
        }
        categorias.save(new Categoria(nome.trim()));
    }

    public void alternarCategoria(Long id) {
        Categoria c = categorias.findById(id).orElseThrow(() -> new RegraNegocioException("Categoria não encontrada."));
        c.setAtiva(!c.isAtiva());
    }

    /** O administrador cadastra síndicos, porteiros e outros administradores, já ativos. */
    public Usuario criarUsuario(Condominio c, Perfil perfil, String nome, String email, String senha) {
        if (perfil != Perfil.SINDICO && perfil != Perfil.PORTARIA && perfil != Perfil.ADMIN) {
            throw new RegraNegocioException("Moradores e prestadores solicitam o próprio cadastro.");
        }
        Usuario u = cadastro.novaConta(new CadastroService.DadosConta(nome, email, null, senha, senha, true), perfil,
                perfil == Perfil.ADMIN ? null : c);
        u.setSituacao(SituacaoCadastro.ATIVO);
        usuarios.save(u);
        if (perfil == Perfil.SINDICO) {
            c.setSindico(u);
        }
        return u;
    }

    public void alterarSituacao(Long usuarioId, SituacaoCadastro situacao, Usuario admin) {
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
        if (u.getId().equals(admin.getId())) {
            throw new RegraNegocioException("Você não pode alterar a situação da própria conta.");
        }
        u.setSituacao(situacao);
    }

    /** Gera uma senha provisória, exibida uma única vez ao administrador. */
    public String redefinirSenha(Long usuarioId) {
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new RegraNegocioException("Usuário não encontrado."));
        String letras = "abcdefghjkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append(letras.charAt(random.nextInt(letras.length())));
        }
        u.setSenhaHash(encoder.encode(sb.toString()));
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public Condominio principal() {
        return condominios.findAll().stream().findFirst()
                .orElseThrow(() -> new RegraNegocioException("Nenhum condomínio cadastrado."));
    }

    @Transactional(readOnly = true)
    public List<Bloco> blocos(Condominio c) {
        return blocos.findByCondominioOrderByNome(c);
    }

    @Transactional(readOnly = true)
    public List<Unidade> unidades(Condominio c) {
        return unidades.listarDoCondominio(c);
    }

    @Transactional(readOnly = true)
    public long totalUnidades(Condominio c) {
        return unidades.countByBlocoCondominio(c);
    }

    LocalDateTime agora() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
