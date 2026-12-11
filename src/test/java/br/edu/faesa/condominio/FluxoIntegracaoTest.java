package br.edu.faesa.condominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.RegistroAcesso;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.AvaliacaoRepository;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.HistoricoSolicitacaoRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import br.edu.faesa.condominio.service.AcessoService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

/**
 * Testes de integração pelas rotas HTTP, com o Spring Security ativo e o banco H2 carregado com o cenário
 * simulado (Anexo A: CT08 a CT12).
 */
@SpringBootTest(properties = {"spring.profiles.active=demo", "app.abrir-navegador=false",
        "app.uploads-dir=target/uploads-teste"})
class FluxoIntegracaoTest {

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private PrestadorRepository prestadores;
    @Autowired
    private CategoriaRepository categorias;
    @Autowired
    private SolicitacaoRepository solicitacoes;
    @Autowired
    private AutorizacaoEntradaRepository autorizacoes;
    @Autowired
    private AvaliacaoRepository avaliacoes;
    @Autowired
    private HistoricoSolicitacaoRepository historico;
    @Autowired
    private AcessoService acessos;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private Clock clock;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private RequestPostProcessor como(String email) {
        return user(new UsuarioLogado(usuarios.findByEmailIgnoreCase(email).orElseThrow()));
    }

    private Solicitacao recarregar(Long id) {
        return tx.execute(st -> {
            Solicitacao s = solicitacoes.findById(id).orElseThrow();
            s.getStatus();
            return s;
        });
    }

    @Test
    @DisplayName("CT08: fluxo completo, da solicitação à avaliação, pelas rotas HTTP")
    void fluxoCompleto() throws Exception {
        Long eletrica = categorias.findAllByOrderByNome().stream().filter(c -> c.getNome().equals("Elétrica")).findFirst()
                .orElseThrow().getId();
        Long eletroFacil = prestadores.findAll().stream().filter(p -> "Eletro Fácil".equals(p.getNomeFantasia())).findFirst()
                .orElseThrow().getId();
        String hoje = LocalDate.now(clock).toString();

        mvc.perform(post("/morador/solicitacoes").with(como("ana@demo.test")).with(csrf())
                        .param("categoriaId", eletrica.toString()).param("prestadorId", eletroFacil.toString())
                        .param("descricao", "Disjuntor desarmando").param("dataDesejada", hoje).param("periodo", "MANHA"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/morador"));
        Long id = solicitacoes.findAll().stream().map(Solicitacao::getId).max(Comparator.naturalOrder()).orElseThrow();
        assertEquals(StatusSolicitacao.PENDENTE, recarregar(id).getStatus());

        // RN05: o prestador ainda não vê a solicitação pendente
        mvc.perform(post("/prestador/solicitacoes/" + id + "/aceitar").with(como("eletrofacil@demo.test")).with(csrf()));
        assertEquals(StatusSolicitacao.PENDENTE, recarregar(id).getStatus());

        mvc.perform(post("/sindico/solicitacoes/" + id + "/aprovar").with(como("sindico@demo.test")).with(csrf())
                        .param("dataInicio", hoje).param("dataFim", hoje).param("horaInicio", "08:00").param("horaFim", "17:00"))
                .andExpect(redirectedUrl("/sindico"));
        assertEquals(StatusSolicitacao.APROVADA, recarregar(id).getStatus());
        String codigo = tx.execute(st -> autorizacoes.findFirstBySolicitacaoOrderByIdDesc(solicitacoes.findById(id).orElseThrow())
                .map(AutorizacaoEntrada::getCodigo).orElseThrow());

        mvc.perform(post("/prestador/solicitacoes/" + id + "/aceitar").with(como("eletrofacil@demo.test")).with(csrf()))
                .andExpect(redirectedUrl("/prestador"));
        assertEquals(StatusSolicitacao.ACEITA, recarregar(id).getStatus());

        mvc.perform(post("/portaria/validar").with(como("portaria@demo.test")).with(csrf()).param("codigo", codigo))
                .andExpect(redirectedUrl("/portaria"));
        Long autorizacaoId = tx.execute(st -> autorizacoes.findByCodigoIgnoreCase(codigo).orElseThrow().getId());
        mvc.perform(post("/portaria/autorizacoes/" + autorizacaoId + "/entrada").with(como("portaria@demo.test")).with(csrf()))
                .andExpect(redirectedUrl("/portaria"));
        assertEquals(StatusSolicitacao.EM_EXECUCAO, recarregar(id).getStatus());

        mvc.perform(multipart("/prestador/solicitacoes/" + id + "/concluir").with(como("eletrofacil@demo.test")).with(csrf())
                        .param("descricaoExecucao", "Troca do disjuntor").param("valor", "130.00").param("garantiaDias", "90"))
                .andExpect(redirectedUrl("/prestador"));
        assertEquals(StatusSolicitacao.CONCLUIDA, recarregar(id).getStatus());

        mvc.perform(post("/portaria/autorizacoes/" + autorizacaoId + "/saida").with(como("portaria@demo.test")).with(csrf()))
                .andExpect(redirectedUrl("/portaria"));

        mvc.perform(post("/morador/solicitacoes/" + id + "/confirmar").with(como("ana@demo.test")).with(csrf())
                        .param("forma", "PIX").param("valor", "130.00"))
                .andExpect(redirectedUrl("/morador/solicitacoes/" + id + "/avaliar"));
        assertEquals(StatusSolicitacao.FINALIZADA, recarregar(id).getStatus());

        mvc.perform(post("/morador/solicitacoes/" + id + "/avaliar").with(como("ana@demo.test")).with(csrf())
                        .param("nota", "5"))
                .andExpect(redirectedUrl("/morador"));
        tx.executeWithoutResult(st -> {
            Solicitacao s = solicitacoes.findById(id).orElseThrow();
            assertTrue(avaliacoes.existsBySolicitacao(s));
            // RNF04: cada mudança de situação ficou no histórico (pendente, aprovada, aceita, em execução, concluída, finalizada)
            assertEquals(6, historico.findBySolicitacaoOrderByDataHoraAscIdAsc(s).size());
        });
    }

    @Test
    @DisplayName("CT09: controle de acesso por perfil, sessão e proteção contra CSRF")
    void controleDeAcesso() throws Exception {
        mvc.perform(get("/sindico").with(como("ana@demo.test"))).andExpect(status().isForbidden());
        mvc.perform(get("/morador")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/morador/solicitacoes/1024/cancelar").with(como("ana@demo.test"))).andExpect(status().isForbidden());
        // RN11: Ana não abre a solicitação de Carlos
        mvc.perform(get("/morador/solicitacoes/1022/confirmar").with(como("ana@demo.test"))).andExpect(status().isNotFound());
        mvc.perform(get("/portaria").with(como("sindico@demo.test"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(como("portaria@demo.test"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CT10: cadastro de morador fica pendente até a aprovação do síndico")
    void cadastroPendente() throws Exception {
        Long unidade = tx.execute(st -> usuarios.findByEmailIgnoreCase("ana@demo.test").orElseThrow().getUnidade().getId());
        mvc.perform(post("/cadastro/morador").with(csrf()).param("nome", "Morador de Teste").param("email", "novo@demo.test")
                        .param("unidadeId", unidade.toString()).param("senha", "senha12345").param("confirmacao", "senha12345")
                        .param("consentimento", "true"))
                .andExpect(redirectedUrl("/login?cadastrado"));
        Usuario novo = usuarios.findByEmailIgnoreCase("novo@demo.test").orElseThrow();
        assertEquals(SituacaoCadastro.PENDENTE, novo.getSituacao());
        assertFalse(new UsuarioLogado(novo).isEnabled());

        mvc.perform(post("/sindico/cadastros/" + novo.getId() + "/aprovar").with(como("sindico@demo.test")).with(csrf()))
                .andExpect(redirectedUrl("/sindico/cadastros"));
        assertTrue(new UsuarioLogado(usuarios.findByEmailIgnoreCase("novo@demo.test").orElseThrow()).isEnabled());
    }

    @Test
    @DisplayName("CT11: só o administrador cadastra categorias")
    void administrador() throws Exception {
        mvc.perform(post("/admin/categorias").with(como("admin@demo.test")).with(csrf()).param("nome", "Jardinagem"))
                .andExpect(redirectedUrl("/admin/categorias"));
        assertTrue(categorias.existsByNomeIgnoreCase("Jardinagem"));
        mvc.perform(post("/admin/categorias").with(como("ana@demo.test")).with(csrf()).param("nome", "Dedetização"))
                .andExpect(status().isForbidden());
        assertFalse(categorias.existsByNomeIgnoreCase("Dedetização"));
    }

    @Test
    @DisplayName("CT12: registros de acesso do dia, incluindo a tentativa negada às 09:02")
    void registrosDoDia() {
        tx.executeWithoutResult(st -> {
            var condominio = usuarios.findByEmailIgnoreCase("sindico@demo.test").orElseThrow().getCondominio();
            LocalDate hoje = LocalDate.now(clock);
            List<RegistroAcesso> registros = acessos.doPeriodo(condominio, hoje, hoje);
            assertNotNull(registros);
            assertTrue(registros.stream().anyMatch(r -> r.getTipo() == TipoRegistro.NEGADO
                    && r.getAutorizacao().getCodigo().equals("PF-9X4T") && r.getDataHora().getHour() == 9));
            assertTrue(registros.stream().anyMatch(r -> r.getTipo() == TipoRegistro.ENTRADA
                    && r.getAutorizacao().getCodigo().equals("PF-2M8D")));
            assertTrue(registros.stream().anyMatch(r -> r.getTipo() == TipoRegistro.ENTRADA
                    && r.getAutorizacao().getCodigo().equals("PF-7K3Q")));
        });
    }
}
