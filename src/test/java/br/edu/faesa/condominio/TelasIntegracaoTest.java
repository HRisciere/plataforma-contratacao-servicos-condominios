package br.edu.faesa.condominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import br.edu.faesa.condominio.security.UsuarioLogado;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

/** Abre todas as telas de cada perfil e executa as ações do síndico e do morador pelas rotas HTTP. */
@SpringBootTest(properties = {"spring.profiles.active=demo", "app.abrir-navegador=false",
        "app.uploads-dir=target/uploads-teste"})
class TelasIntegracaoTest {

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private PrestadorRepository prestadores;
    @Autowired
    private UnidadeRepository unidades;
    @Autowired
    private SolicitacaoRepository solicitacoes;
    @Autowired
    private TransactionTemplate tx;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private RequestPostProcessor como(String email) {
        return user(new UsuarioLogado(usuarios.findByEmailIgnoreCase(email).orElseThrow()));
    }

    private Long prestadorId(String nomeFantasia) {
        return prestadores.findAll().stream().filter(p -> nomeFantasia.equals(p.getNomeFantasia()))
                .map(Prestador::getId).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Todas as telas de cada perfil abrem sem erro")
    void todasAsTelasAbrem() throws Exception {
        Long unidade = unidades.findAll().getFirst().getId();
        Map<String, List<String>> telas = Map.of(
                "ana@demo.test", List.of("/morador", "/morador?filtro=andamento", "/morador?filtro=finalizadas",
                        "/morador/nova", "/morador/nova?categoria=1", "/morador/historico",
                        "/morador/solicitacoes/1020/confirmar", "/morador/solicitacoes/1015/avaliar", "/notificacoes"),
                "paulo@demo.test", List.of("/morador/solicitacoes/1016/outro-prestador"),
                "sindico@demo.test", List.of("/sindico", "/sindico/solicitacoes", "/sindico/solicitacoes?status=PENDENTE",
                        "/sindico/solicitacoes/1015", "/sindico/solicitacoes/1023", "/sindico/solicitacoes/1019",
                        "/sindico/cadastros", "/sindico/prestadores", "/sindico/registros", "/sindico/regras",
                        "/sindico/historico", "/sindico/historico?unidade=" + unidade, "/notificacoes"),
                "fernanda@demo.test", List.of("/prestador", "/prestador/solicitacoes/1022/concluir",
                        "/prestador/avaliacoes", "/notificacoes"),
                "portaria@demo.test", List.of("/portaria", "/portaria/registros", "/notificacoes"),
                "admin@demo.test", List.of("/admin", "/admin/categorias", "/admin/usuarios", "/notificacoes"));
        for (var e : telas.entrySet()) {
            for (String url : e.getValue()) {
                MvcResult r = mvc.perform(get(url).with(como(e.getKey()))).andReturn();
                assertEquals(200, r.getResponse().getStatus(), e.getKey() + " " + url);
            }
        }
        for (String url : List.of("/login", "/cadastro", "/cadastro?tipo=prestador")) {
            assertEquals(200, mvc.perform(get(url)).andReturn().getResponse().getStatus(), url);
        }
    }

    @Test
    @DisplayName("Síndico recusa com justificativa, bloqueia e desbloqueia prestador e altera as regras")
    void acoesDoSindico() throws Exception {
        mvc.perform(post("/sindico/solicitacoes/1023/recusar").with(como("sindico@demo.test")).with(csrf())
                .param("justificativa", "Montagem deve ser feita após a reforma do bloco."));
        assertEquals(StatusSolicitacao.RECUSADA, solicitacoes.findById(1023L).orElseThrow().getStatus());

        Long faz = prestadorId("Faz Tudo");
        mvc.perform(post("/sindico/prestadores/" + faz + "/desbloquear").with(como("sindico@demo.test")).with(csrf()));
        assertFalse(prestadores.findById(faz).orElseThrow().isBloqueado());
        mvc.perform(post("/sindico/prestadores/" + faz + "/bloquear").with(como("sindico@demo.test")).with(csrf())
                .param("motivo", "Nova ocorrência"));
        assertTrue(prestadores.findById(faz).orElseThrow().isBloqueado());

        var requisicao = post("/sindico/regras").with(como("sindico@demo.test")).with(csrf()).param("prazoMaximo", "20");
        for (int dia = 1; dia <= 6; dia++) {
            requisicao.param("ativo" + dia, "on").param("inicio" + dia, "08:00").param("fim" + dia, dia == 6 ? "12:00" : "18:00");
        }
        mvc.perform(requisicao);
        tx.executeWithoutResult(st -> {
            var c = usuarios.findByEmailIgnoreCase("sindico@demo.test").orElseThrow().getCondominio();
            assertEquals(20, c.getPrazoMaxAutorizacaoDias());
            assertEquals(6, c.getHorarios().size());
        });
    }

    @Test
    @DisplayName("Morador cancela uma solicitação pendente e indica outro prestador após a recusa (RN09, RN10)")
    void acoesDoMorador() throws Exception {
        mvc.perform(post("/morador/solicitacoes/1024/cancelar").with(como("ana@demo.test")).with(csrf()));
        assertEquals(StatusSolicitacao.CANCELADA, solicitacoes.findById(1024L).orElseThrow().getStatus());

        mvc.perform(post("/morador/solicitacoes/1016/outro-prestador").with(como("paulo@demo.test")).with(csrf())
                .param("prestadorId", prestadorId("Hidro Reparos").toString()));
        // Hidro Reparos recusou antes; outro prestador apto de Hidráulica não existe (Cano Certo tem média 3,6),
        // então a troca para o mesmo prestador continua permitida, mas a solicitação volta para o síndico.
        assertEquals(StatusSolicitacao.PENDENTE, solicitacoes.findById(1016L).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Administrador cria bloco, síndico e redefine senha")
    void acoesDoAdministrador() throws Exception {
        long antes = unidades.count();
        mvc.perform(post("/admin/blocos").with(como("admin@demo.test")).with(csrf())
                .param("nome", "C").param("andares", "2").param("aptosPorAndar", "2"));
        assertEquals(antes + 4, unidades.count());
        mvc.perform(post("/admin/usuarios").with(como("admin@demo.test")).with(csrf())
                .param("perfil", "PORTARIA").param("nome", "Nova Portaria").param("email", "nova.portaria@demo.test")
                .param("senha", "senha12345"));
        assertTrue(usuarios.findByEmailIgnoreCase("nova.portaria@demo.test").isPresent());
        Long id = usuarios.findByEmailIgnoreCase("nova.portaria@demo.test").orElseThrow().getId();
        mvc.perform(post("/admin/usuarios/" + id + "/senha").with(como("admin@demo.test")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/condominio").with(como("admin@demo.test")).with(csrf())
                .param("nome", "Residencial Parque das Flores").param("endereco", "Endereço fictício").param("cnpj", ""));
    }
}
