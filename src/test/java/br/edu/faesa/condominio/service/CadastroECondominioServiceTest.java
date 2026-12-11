package br.edu.faesa.condominio.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.faesa.condominio.config.RelogioConfig;
import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.BlocoRepository;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.CondominioRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import br.edu.faesa.condominio.service.CadastroService.DadosConta;
import br.edu.faesa.condominio.service.CondominioService.Intervalo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Testes unitários do cadastro (RF02, RN01), das regras do condomínio (RF06) e da área do administrador (RF04, RF05). */
class CadastroECondominioServiceTest {

    private UsuarioRepository usuarios;
    private UnidadeRepository unidades;
    private BlocoRepository blocos;
    private CategoriaRepository categorias;
    private CadastroService cadastro;
    private CondominioService condominioService;
    private Condominio condominio;
    private Unidade unidade;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        unidades = mock(UnidadeRepository.class);
        blocos = mock(BlocoRepository.class);
        categorias = mock(CategoriaRepository.class);
        when(usuarios.save(any())).thenAnswer(i -> i.getArgument(0));
        when(blocos.save(any())).thenAnswer(i -> i.getArgument(0));
        Clock clock = Clock.fixed(LocalDate.of(2026, 10, 19).atTime(9, 40).atZone(RelogioConfig.FUSO).toInstant(),
                RelogioConfig.FUSO);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        condominio = new Condominio("Residencial de teste");
        condominio.setId(1L);
        unidade = new Unidade(new Bloco(condominio, "A"), "101");
        unidade.setId(5L);
        when(unidades.findById(5L)).thenReturn(Optional.of(unidade));
        cadastro = new CadastroService(usuarios, mock(PrestadorRepository.class), unidades, categorias,
                mock(CondominioRepository.class), mock(NotificacaoService.class), encoder, clock);
        condominioService = new CondominioService(mock(CondominioRepository.class), blocos, unidades, categorias,
                usuarios, cadastro, encoder, clock);
    }

    private DadosConta dados(String email, String senha, String confirmacao, boolean consentimento) {
        return new DadosConta("Morador de Teste", email, null, senha, confirmacao, consentimento);
    }

    @Test
    @DisplayName("RF02 / RN01: o cadastro do morador fica pendente, vinculado à unidade, com senha cifrada")
    void cadastroDeMorador() {
        Usuario u = cadastro.solicitarMorador(dados("Novo@Demo.test", "senha12345", "senha12345", true), 5L);
        assertEquals(SituacaoCadastro.PENDENTE, u.getSituacao());
        assertEquals(Perfil.MORADOR, u.getPerfil());
        assertEquals(unidade, u.getUnidade());
        assertEquals("novo@demo.test", u.getEmail());
        assertTrue(u.getSenhaHash().startsWith("$2"));
    }

    @Test
    @DisplayName("RF02: validações do cadastro (e-mail, senha, confirmação, LGPD, e-mail repetido, unidade)")
    void validacoesDoCadastro() {
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("invalido", "senha12345", "senha12345", true), 5L));
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("a@b.com", "curta", "curta", true), 5L));
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("a@b.com", "senha12345", "outra12345", true), 5L));
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("a@b.com", "senha12345", "senha12345", false), 5L));
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("a@b.com", "senha12345", "senha12345", true), 99L));
        when(usuarios.existsByEmailIgnoreCase("repetido@b.com")).thenReturn(true);
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarMorador(dados("repetido@b.com", "senha12345", "senha12345", true), 5L));
    }

    @Test
    @DisplayName("RF02: o prestador precisa de CPF ou CNPJ válido e ao menos uma categoria")
    void validacoesDoPrestador() {
        DadosConta d = dados("prestador@b.com", "senha12345", "senha12345", true);
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarPrestador(d, "123", null, List.of(1L)));
        when(categorias.findAllById(any())).thenReturn(List.of());
        assertThrows(RegraNegocioException.class, () -> cadastro.solicitarPrestador(d, "12345678901", null, List.of(1L)));
    }

    @Test
    @DisplayName("RN01: o síndico aprova apenas cadastros pendentes do próprio condomínio")
    void aprovacaoDoSindico() {
        Usuario sindico = new Usuario();
        sindico.setCondominio(condominio);
        Usuario pendente = cadastro.solicitarMorador(dados("p@b.com", "senha12345", "senha12345", true), 5L);
        pendente.setId(7L);
        when(usuarios.findById(7L)).thenReturn(Optional.of(pendente));
        cadastro.aprovar(7L, sindico);
        assertEquals(SituacaoCadastro.ATIVO, pendente.getSituacao());
        assertThrows(RegraNegocioException.class, () -> cadastro.aprovar(7L, sindico));
    }

    @Test
    @DisplayName("RF06: regras do condomínio validam o prazo e o horário de cada dia")
    void regrasDoCondominio() {
        Map<Integer, Intervalo> porDia = new HashMap<>();
        porDia.put(1, new Intervalo(LocalTime.of(8, 0), LocalTime.of(17, 0)));
        porDia.put(7, null);
        assertThrows(RegraNegocioException.class, () -> condominioService.atualizarRegras(condominio, porDia, 0));
        Map<Integer, Intervalo> invertido = Map.of(1, new Intervalo(LocalTime.of(17, 0), LocalTime.of(8, 0)));
        assertThrows(RegraNegocioException.class, () -> condominioService.atualizarRegras(condominio, invertido, 30));
        condominioService.atualizarRegras(condominio, porDia, 15);
        assertEquals(15, condominio.getPrazoMaxAutorizacaoDias());
        assertEquals(1, condominio.getHorarios().size());
    }

    @Test
    @DisplayName("RF04: o bloco é criado com as unidades numeradas por andar")
    void criarBloco() {
        condominioService.criarBloco(condominio, "c", 8, 4);
        verify(unidades, times(32)).save(any(Unidade.class));
        assertThrows(RegraNegocioException.class, () -> condominioService.criarBloco(condominio, "D", 0, 4));
    }

    @Test
    @DisplayName("RF05: o administrador cria síndicos e porteiros, mas não moradores")
    void criarUsuario() {
        Usuario s = condominioService.criarUsuario(condominio, Perfil.SINDICO, "Síndico Novo", "sindico2@b.com", "senha12345");
        assertEquals(SituacaoCadastro.ATIVO, s.getSituacao());
        assertEquals(s, condominio.getSindico());
        assertThrows(RegraNegocioException.class, () ->
                condominioService.criarUsuario(condominio, Perfil.MORADOR, "Morador", "m@b.com", "senha12345"));
    }

    @Test
    @DisplayName("RF05: a senha provisória tem 10 caracteres e o administrador não altera a própria situação")
    void senhaESituacao() {
        Usuario u = new Usuario();
        u.setId(8L);
        when(usuarios.findById(8L)).thenReturn(Optional.of(u));
        assertEquals(10, condominioService.redefinirSenha(8L).length());
        assertNotNull(u.getSenhaHash());
        assertThrows(RegraNegocioException.class, () -> condominioService.alterarSituacao(8L, SituacaoCadastro.INATIVO, u));
    }

    @Test
    @DisplayName("RF18: a foto do serviço é salva com nome gerado; outros formatos e nomes suspeitos são rejeitados")
    void fotoDoServico(@TempDir Path pasta) throws Exception {
        ArquivoService arquivos = new ArquivoService(pasta.toString());
        assertNull(arquivos.salvarImagem(null));
        String nome = arquivos.salvarImagem(new MockMultipartFile("foto", "pia.png", "image/png", new byte[] {1, 2, 3}));
        assertTrue(Files.exists(pasta.resolve(nome)));
        assertNotNull(arquivos.caminho(nome));
        assertNull(arquivos.caminho("../application.properties"));
        assertThrows(RegraNegocioException.class, () ->
                arquivos.salvarImagem(new MockMultipartFile("foto", "virus.exe", "application/octet-stream", new byte[] {1})));
    }
}
