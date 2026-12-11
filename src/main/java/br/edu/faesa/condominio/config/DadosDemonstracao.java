package br.edu.faesa.condominio.config;

import br.edu.faesa.condominio.domain.AutorizacaoEntrada;
import br.edu.faesa.condominio.domain.Avaliacao;
import br.edu.faesa.condominio.domain.Bloco;
import br.edu.faesa.condominio.domain.Categoria;
import br.edu.faesa.condominio.domain.Condominio;
import br.edu.faesa.condominio.domain.Enums.FormaPagamento;
import br.edu.faesa.condominio.domain.Enums.Perfil;
import br.edu.faesa.condominio.domain.Enums.Periodo;
import br.edu.faesa.condominio.domain.Enums.SituacaoAutorizacao;
import br.edu.faesa.condominio.domain.Enums.SituacaoCadastro;
import br.edu.faesa.condominio.domain.Enums.StatusSolicitacao;
import br.edu.faesa.condominio.domain.Enums.TipoRegistro;
import br.edu.faesa.condominio.domain.HistoricoSolicitacao;
import br.edu.faesa.condominio.domain.HorarioPermitido;
import br.edu.faesa.condominio.domain.Notificacao;
import br.edu.faesa.condominio.domain.Pagamento;
import br.edu.faesa.condominio.domain.Prestador;
import br.edu.faesa.condominio.domain.RegistroAcesso;
import br.edu.faesa.condominio.domain.Solicitacao;
import br.edu.faesa.condominio.domain.Unidade;
import br.edu.faesa.condominio.domain.Usuario;
import br.edu.faesa.condominio.repository.AutorizacaoEntradaRepository;
import br.edu.faesa.condominio.repository.AvaliacaoRepository;
import br.edu.faesa.condominio.repository.BlocoRepository;
import br.edu.faesa.condominio.repository.CategoriaRepository;
import br.edu.faesa.condominio.repository.CondominioRepository;
import br.edu.faesa.condominio.repository.HistoricoSolicitacaoRepository;
import br.edu.faesa.condominio.repository.NotificacaoRepository;
import br.edu.faesa.condominio.repository.PagamentoRepository;
import br.edu.faesa.condominio.repository.PrestadorRepository;
import br.edu.faesa.condominio.repository.RegistroAcessoRepository;
import br.edu.faesa.condominio.repository.SolicitacaoRepository;
import br.edu.faesa.condominio.repository.UnidadeRepository;
import br.edu.faesa.condominio.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cenário simulado do artigo (seção Metodologia): Residencial Parque das Flores, nome fictício, com 2 blocos
 * de 8 andares e 4 apartamentos por andar, 12 moradores, 8 prestadores e 20 solicitações (#1006 a #1025).
 * Todos os nomes, documentos e contatos são fictícios. As datas são relativas ao relógio da aplicação, que no
 * perfil demo começa em 19/10/2026 às 09:40.
 */
@Component
@Profile("demo")
public class DadosDemonstracao implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosDemonstracao.class);
    public static final String SENHA = "senha123";
    private static final LocalTime H8 = LocalTime.of(8, 0);
    private static final LocalTime H12 = LocalTime.of(12, 0);
    private static final LocalTime H13 = LocalTime.of(13, 0);
    private static final LocalTime H17 = LocalTime.of(17, 0);

    private final CondominioRepository condominios;
    private final BlocoRepository blocos;
    private final UnidadeRepository unidades;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final PrestadorRepository prestadores;
    private final SolicitacaoRepository solicitacoes;
    private final AutorizacaoEntradaRepository autorizacoes;
    private final RegistroAcessoRepository registros;
    private final PagamentoRepository pagamentos;
    private final AvaliacaoRepository avaliacoes;
    private final HistoricoSolicitacaoRepository historico;
    private final NotificacaoRepository notificacoes;
    private final PasswordEncoder encoder;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    private final Map<String, Categoria> cat = new HashMap<>();
    private final Map<String, Unidade> uni = new HashMap<>();
    private String senhaHash;
    private LocalDate hoje;
    private Usuario sindico;
    private Usuario jose;

    public DadosDemonstracao(CondominioRepository condominios, BlocoRepository blocos, UnidadeRepository unidades,
                             CategoriaRepository categorias, UsuarioRepository usuarios, PrestadorRepository prestadores,
                             SolicitacaoRepository solicitacoes, AutorizacaoEntradaRepository autorizacoes,
                             RegistroAcessoRepository registros, PagamentoRepository pagamentos,
                             AvaliacaoRepository avaliacoes, HistoricoSolicitacaoRepository historico,
                             NotificacaoRepository notificacoes, PasswordEncoder encoder, JdbcTemplate jdbc,
                             Clock clock) {
        this.condominios = condominios;
        this.blocos = blocos;
        this.unidades = unidades;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.prestadores = prestadores;
        this.solicitacoes = solicitacoes;
        this.autorizacoes = autorizacoes;
        this.registros = registros;
        this.pagamentos = pagamentos;
        this.avaliacoes = avaliacoes;
        this.historico = historico;
        this.notificacoes = notificacoes;
        this.encoder = encoder;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (condominios.count() > 0) {
            return;
        }
        senhaHash = encoder.encode(SENHA);
        hoje = LocalDate.now(clock);

        for (String nome : List.of("Elétrica", "Hidráulica", "Pintura", "Montagem de móveis", "Ar-condicionado")) {
            cat.put(nome, categorias.save(new Categoria(nome)));
        }

        Condominio c = new Condominio("Residencial Parque das Flores");
        c.setEndereco("Endereço fictício, Vitória/ES");
        for (int dia = 1; dia <= 5; dia++) {
            c.getHorarios().add(new HorarioPermitido(c, dia, H8, H17));
        }
        c.getHorarios().add(new HorarioPermitido(c, 6, H8, H12));
        condominios.save(c);
        for (String nomeBloco : List.of("A", "B")) {
            Bloco b = blocos.save(new Bloco(c, nomeBloco));
            for (int andar = 1; andar <= 8; andar++) {
                for (int apto = 1; apto <= 4; apto++) {
                    Unidade u = unidades.save(new Unidade(b, String.format("%d%02d", andar, apto)));
                    uni.put(u.getRotulo(), u);
                }
            }
        }

        usuario(null, Perfil.ADMIN, "Equipe de suporte", "admin@demo.test", null);
        sindico = usuario(c, Perfil.SINDICO, "Ricardo Almeida", "sindico@demo.test", null);
        c.setSindico(sindico);
        jose = usuario(c, Perfil.PORTARIA, "José Ferreira", "portaria@demo.test", null);
        usuario(c, Perfil.PORTARIA, "Marcos Silva", "marcos.portaria@demo.test", null);

        Usuario ana = usuario(c, Perfil.MORADOR, "Ana Souza", "ana@demo.test", "A-101");
        Usuario marina = usuario(c, Perfil.MORADOR, "Marina Souza", "marina@demo.test", "A-101");
        Usuario carlos = usuario(c, Perfil.MORADOR, "Carlos Mendes", "carlos@demo.test", "B-204");
        Usuario juliana = usuario(c, Perfil.MORADOR, "Juliana Rocha", "juliana@demo.test", "A-503");
        Usuario gustavo = usuario(c, Perfil.MORADOR, "Gustavo Rocha", "gustavo@demo.test", "A-503");
        Usuario paulo = usuario(c, Perfil.MORADOR, "Paulo Lima", "paulo@demo.test", "B-801");
        Usuario beatriz = usuario(c, Perfil.MORADOR, "Beatriz Gomes", "beatriz@demo.test", "A-704");
        Usuario rafael = usuario(c, Perfil.MORADOR, "Rafael Teixeira", "rafael@demo.test", "A-202");
        Usuario luana = usuario(c, Perfil.MORADOR, "Luana Martins", "luana@demo.test", "B-302");
        Usuario camila = usuario(c, Perfil.MORADOR, "Camila Duarte", "camila@demo.test", "B-503");
        Usuario diego = usuario(c, Perfil.MORADOR, "Diego Moreira", "diego@demo.test", "A-604");
        Usuario patricia = usuario(c, Perfil.MORADOR, "Patrícia Nogueira", "patricia@demo.test", "B-702");
        Usuario pendente = usuario(c, Perfil.MORADOR, "Thiago Alves", "thiago@demo.test", "B-404");
        pendente.setSituacao(SituacaoCadastro.PENDENTE);

        Prestador eletro = prestador(c, "Eletro Fácil", "Roberto Nunes", "eletrofacil@demo.test", "11122233344", "4.8", 23, "Elétrica");
        Prestador hidro = prestador(c, "Hidro Reparos", "Fernanda Costa", "fernanda@demo.test", "90321863712", "4.6", 15, "Hidráulica");
        Prestador pinta = prestador(c, "Pinta Bem", "Sérgio Araújo", "pintabem@demo.test", "12345678901", "4.2", 9, "Pintura");
        Prestador monta = prestador(c, "Monta Já", "Lucas Pereira", "montaja@demo.test", "22233344455", "4.9", 31, "Montagem de móveis");
        Prestador clima = prestador(c, "Clima Total", "André Martins", "climatotal@demo.test", "33344455566", "4.5", 12, "Ar-condicionado");
        Prestador luz = prestador(c, "Luz & Cia", "Tiago Barros", "luzecia@demo.test", "44455566677", "5.0", 2, "Elétrica");
        Prestador cano = prestador(c, "Cano Certo", "Márcio Dias", "canocerto@demo.test", "55566677788", "3.6", 11, "Hidráulica");
        Prestador faz = prestador(c, "Faz Tudo", "Rogério Pinto", "faztudo@demo.test", "66677788899", "4.1", 7, "Montagem de móveis");

        // Numeração das solicitações a partir de #1006, como nos protótipos do artigo.
        jdbc.execute("ALTER TABLE solicitacao ALTER COLUMN id RESTART WITH 1006");

        finalizada(rafael, eletro, "Elétrica", "Troca do chuveiro elétrico", -21, H8, H12, "08:20", "10:05",
                "PF-3HQ8", "95.00", FormaPagamento.DINHEIRO, 30, 5, "Atendimento rápido e organizado.");
        finalizada(luana, pinta, "Pintura", "Pintura do quarto do casal", -20, H8, H17, "08:10", "17:00",
                "PF-7TRA", "480.00", FormaPagamento.PIX, 90, 4, "Bom acabamento, atrasou meio dia.");
        finalizada(camila, monta, "Montagem de móveis", "Montar cama box e cômoda", -18, H13, H17, "13:10", "16:40",
                "PF-K2MV", "200.00", FormaPagamento.CARTAO, 30, 5, null);
        finalizada(diego, clima, "Ar-condicionado", "Instalação de split na sala", -17, H8, H12, "08:15", "11:50",
                "PF-W8CE", "250.00", FormaPagamento.PIX, 90, 4, null);
        finalizada(patricia, cano, "Hidráulica", "Descarga vazando no banheiro social", -16, H8, H12, "08:30", "11:55",
                "PF-N4JD", "140.00", FormaPagamento.PIX, 30, 3, "Precisou voltar no dia seguinte.");

        Solicitacao s1011 = nova(gustavo, eletro, "Elétrica", "Troca do disjuntor do quadro geral", -12, Periodo.MANHA, -14, "10:00");
        status(s1011, sindico, StatusSolicitacao.RECUSADA, -14, "15:20");
        s1011.setJustificativaRecusa("O quadro geral é área comum; o serviço será contratado pela administração.");

        finalizada(marina, faz, "Montagem de móveis", "Montar armário da lavanderia", -14, H8, H12, "08:05", "12:00",
                "PF-Y6PB", "120.00", FormaPagamento.DINHEIRO, 0, 2, "Danificou o rodapé da área de serviço.");
        faz.setBloqueado(true);
        faz.setMotivoBloqueio("Ocorrência em " + hoje.minusDays(13).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"))
                + ": danos no elevador de serviço durante o transporte de móveis.");

        Solicitacao s1013 = nova(carlos, pinta, "Pintura", "Pintura da varanda", -8, Periodo.TARDE, -12, "19:30");
        status(s1013, carlos, StatusSolicitacao.CANCELADA, -11, "08:10");

        finalizada(juliana, luz, "Elétrica", "Instalação de luminárias na cozinha", -12, H13, H17, "13:20", "15:10",
                "PF-Q9LS", "110.00", FormaPagamento.PIX, 60, 5, null);
        Solicitacao s1015 = finalizada(ana, hidro, "Hidráulica", "Troca do sifão do banheiro", -11, H8, H12, "08:40",
                "10:15", "PF-H3UZ", "120.00", FormaPagamento.PIX, 90, 5, "Resolveu rápido e deixou tudo limpo.");

        Solicitacao s1016 = nova(paulo, hidro, "Hidráulica", "Registro do chuveiro pingando", 2, Periodo.MANHA, -6, "20:00");
        AutorizacaoEntrada a1016 = aprovada(s1016, "PF-C5XN", 2, 2, H8, H12, -5, "09:00");
        a1016.setSituacao(SituacaoAutorizacao.CANCELADA);
        status(s1016, hidro.getUsuario(), StatusSolicitacao.RECUSADA_PRESTADOR, -4, "11:30");
        s1016.setJustificativaRecusa("Recusada pelo prestador Hidro Reparos.");

        finalizada(beatriz, luz, "Elétrica", "Troca de tomadas da sala", -6, H8, H12, "08:25", "09:40",
                "PF-R2GT", "80.00", FormaPagamento.PIX, 30, 5, null);

        Solicitacao s1018 = nova(rafael, clima, "Ar-condicionado", "Higienização do split do quarto", 3, Periodo.TARDE, -6, "21:10");
        AutorizacaoEntrada a1018 = aprovada(s1018, "PF-E7KW", 3, 3, H13, H17, -5, "09:15");
        status(s1018, rafael, StatusSolicitacao.CANCELADA, -4, "18:40");
        a1018.setSituacao(SituacaoAutorizacao.CANCELADA);

        // #1019: autorização vencida (válida só em 16/10); a tentativa de hoje às 09:02 foi negada (RN07).
        Solicitacao s1019 = nova(paulo, clima, "Ar-condicionado", "Limpeza do split do quarto", -3, Periodo.MANHA, -6, "19:00");
        AutorizacaoEntrada a1019 = aprovada(s1019, "PF-9X4T", -3, -3, H8, H12, -5, "09:30");
        aceita(s1019, a1019, -5, "14:00");
        registro(a1019, jose, TipoRegistro.NEGADO, 0, "09:02", "A autorização PF-9X4T vale somente em "
                + hoje.minusDays(3).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + ", das 08:00 às 12:00.");

        // #1020: concluída no sábado, aguardando a confirmação da moradora.
        Solicitacao s1020 = nova(ana, monta, "Montagem de móveis", "Montar estante da sala", -2, Periodo.MANHA, -6, "18:00");
        AutorizacaoEntrada a1020 = aprovada(s1020, "PF-6VBM", -2, -2, H8, H12, -5, "10:00");
        aceita(s1020, a1020, -5, "16:00");
        registro(a1020, jose, TipoRegistro.ENTRADA, -2, "08:30", null);
        status(s1020, jose, StatusSolicitacao.EM_EXECUCAO, -2, "08:30");
        s1020.setDescricaoExecucao("Montagem da estante de 5 prateleiras e fixação na parede");
        s1020.setValorCobrado(new BigDecimal("150.00"));
        s1020.setGarantiaDias(30);
        s1020.setConcluidaEm(momento(-2, "11:30"));
        status(s1020, monta.getUsuario(), StatusSolicitacao.CONCLUIDA, -2, "11:30");
        registro(a1020, jose, TipoRegistro.SAIDA, -2, "11:40", null);

        // #1021 e #1022: prestadores no condomínio hoje.
        Solicitacao s1021 = nova(juliana, pinta, "Pintura", "Pintura da sala (2 paredes)", 0, Periodo.MANHA, -6, "12:00");
        AutorizacaoEntrada a1021 = aprovada(s1021, "PF-2M8D", 0, 4, H8, H17, -5, "10:30");
        aceita(s1021, a1021, -4, "09:00");
        registro(a1021, jose, TipoRegistro.ENTRADA, 0, "08:12", null);
        status(s1021, jose, StatusSolicitacao.EM_EXECUCAO, 0, "08:12");

        Solicitacao s1022 = nova(carlos, hidro, "Hidráulica", "Vazamento sob a pia da cozinha", 0, Periodo.MANHA, -3, "20:15");
        AutorizacaoEntrada a1022 = aprovada(s1022, "PF-7K3Q", 0, 0, H8, H12, -2, "09:00");
        aceita(s1022, a1022, -2, "10:20");
        registro(a1022, jose, TipoRegistro.ENTRADA, 0, "08:35", null);
        status(s1022, jose, StatusSolicitacao.EM_EXECUCAO, 0, "08:35");

        Solicitacao s1023 = nova(beatriz, monta, "Montagem de móveis", "Montar guarda-roupa de 6 portas", 2, Periodo.TARDE, -1, "19:45");
        Solicitacao s1024 = nova(ana, eletro, "Elétrica", "Tomada da cozinha sem energia", 1, Periodo.MANHA, 0, "07:50");
        Solicitacao s1025 = nova(beatriz, hidro, "Hidráulica", "Chuveiro com baixa pressão", 3, Periodo.MANHA, -1, "18:30");
        aprovada(s1025, "PF-5H2N", 3, 3, H8, H12, 0, "08:50");

        notificar(sindico, s1024, "Nova solicitação #1024 de Ana Souza (A-101), Elétrica, aguardando análise.", 0, "07:50");
        notificar(sindico, s1023, "Nova solicitação #1023 de Beatriz Gomes (A-704), Montagem de móveis, aguardando análise.", -1, "19:45");
        notificar(sindico, null, "Novo cadastro de morador aguardando aprovação: Thiago Alves (B-404).", -1, "21:00");
        notificar(ana, s1020, "Monta Já concluiu o serviço #1020 (R$ 150,00). Confirme a conclusão e registre o pagamento.", -2, "11:30");
        notificar(hidro.getUsuario(), s1025, "Nova solicitação #1025 aprovada pelo síndico: Hidráulica, Bloco A, apto 704. Aceite ou recuse.", 0, "08:50");
        notificar(paulo, s1016, "Hidro Reparos recusou a solicitação #1016. Você pode indicar outro prestador.", -4, "11:30");

        log.info("Dados de demonstração carregados: {} unidades, {} usuários, {} solicitações. Senha de todas as contas: {}",
                unidades.count(), usuarios.count(), solicitacoes.count(), SENHA);
        if (s1015 == null || s1023 == null || s1024 == null) {
            throw new IllegalStateException("Falha ao carregar os dados de demonstração.");
        }
    }

    // ---------------------------------------------------------------- auxiliares

    private Usuario usuario(Condominio c, Perfil perfil, String nome, String email, String unidade) {
        Usuario u = new Usuario();
        u.setCondominio(c);
        u.setUnidade(unidade == null ? null : uni.get(unidade));
        u.setNome(nome);
        u.setEmail(email);
        u.setSenhaHash(senhaHash);
        u.setPerfil(perfil);
        u.setSituacao(SituacaoCadastro.ATIVO);
        u.setCriadoEm(momento(-60, "09:00"));
        return usuarios.save(u);
    }

    private Prestador prestador(Condominio c, String fantasia, String nome, String email, String documento,
                                String media, int total, String categoria) {
        Usuario u = usuario(c, Perfil.PRESTADOR, nome, email, null);
        Prestador p = new Prestador();
        p.setUsuario(u);
        p.setNomeFantasia(fantasia);
        p.setDocumento(documento);
        p.setMediaAvaliacao(new BigDecimal(media));
        p.setTotalAvaliacoes(total);
        p.getCategorias().add(cat.get(categoria));
        return prestadores.save(p);
    }

    private Solicitacao nova(Usuario morador, Prestador p, String categoria, String descricao, int diaDesejado,
                             Periodo periodo, int diaCriacao, String hora) {
        Solicitacao s = new Solicitacao();
        s.setMorador(morador);
        s.setUnidade(morador.getUnidade());
        s.setPrestador(p);
        s.setCategoria(cat.get(categoria));
        s.setDescricao(descricao);
        s.setDataDesejada(hoje.plusDays(diaDesejado));
        s.setPeriodo(periodo);
        s.setStatus(StatusSolicitacao.PENDENTE);
        s.setCriadaEm(momento(diaCriacao, hora));
        solicitacoes.save(s);
        historico.save(new HistoricoSolicitacao(s, morador, null, StatusSolicitacao.PENDENTE, s.getCriadaEm()));
        return s;
    }

    private AutorizacaoEntrada aprovada(Solicitacao s, String codigo, int diaInicio, int diaFim, LocalTime hi,
                                        LocalTime hf, int diaAprovacao, String hora) {
        AutorizacaoEntrada a = new AutorizacaoEntrada();
        a.setSolicitacao(s);
        a.setSindico(sindico);
        a.setCodigo(codigo);
        a.setDataInicio(hoje.plusDays(diaInicio));
        a.setDataFim(hoje.plusDays(diaFim));
        a.setHoraInicio(hi);
        a.setHoraFim(hf);
        a.setSituacao(SituacaoAutorizacao.AGUARDANDO_ACEITE);
        a.setCriadaEm(momento(diaAprovacao, hora));
        autorizacoes.save(a);
        status(s, sindico, StatusSolicitacao.APROVADA, diaAprovacao, hora);
        return a;
    }

    private void aceita(Solicitacao s, AutorizacaoEntrada a, int dia, String hora) {
        a.setSituacao(SituacaoAutorizacao.ATIVA);
        status(s, s.getPrestador().getUsuario(), StatusSolicitacao.ACEITA, dia, hora);
    }

    /** Fluxo completo de um serviço já finalizado, com entrada, saída, pagamento e avaliação. */
    private Solicitacao finalizada(Usuario morador, Prestador p, String categoria, String descricao, int dia,
                                   LocalTime hi, LocalTime hf, String entrada, String saida, String codigo,
                                   String valor, FormaPagamento forma, int garantia, int nota, String comentario) {
        Solicitacao s = nova(morador, p, categoria, descricao, dia, hi.isBefore(H12) ? Periodo.MANHA : Periodo.TARDE,
                dia - 3, "19:00");
        AutorizacaoEntrada a = aprovada(s, codigo, dia, dia, hi, hf, dia - 2, "09:00");
        aceita(s, a, dia - 2, "13:00");
        registro(a, jose, TipoRegistro.ENTRADA, dia, entrada, null);
        status(s, jose, StatusSolicitacao.EM_EXECUCAO, dia, entrada);
        s.setDescricaoExecucao(descricao);
        s.setValorCobrado(new BigDecimal(valor));
        s.setGarantiaDias(garantia);
        LocalDateTime conclusao = momento(dia, saida).minusMinutes(10);
        s.setConcluidaEm(conclusao);
        status(s, p.getUsuario(), StatusSolicitacao.CONCLUIDA, dia, conclusao.toLocalTime().toString());
        registro(a, jose, TipoRegistro.SAIDA, dia, saida, null);
        Pagamento pg = new Pagamento();
        pg.setSolicitacao(s);
        pg.setForma(forma);
        pg.setValor(new BigDecimal(valor));
        pg.setRegistradoEm(momento(dia, "18:00"));
        pagamentos.save(pg);
        a.setSituacao(SituacaoAutorizacao.ENCERRADA);
        status(s, morador, StatusSolicitacao.FINALIZADA, dia, "18:00");
        Avaliacao av = new Avaliacao();
        av.setSolicitacao(s);
        av.setNota(nota);
        av.setComentario(comentario);
        av.setCriadaEm(momento(dia, "18:05"));
        avaliacoes.save(av);
        return s;
    }

    private void status(Solicitacao s, Usuario responsavel, StatusSolicitacao novo, int dia, String hora) {
        StatusSolicitacao anterior = s.getStatus();
        s.setStatus(novo);
        historico.save(new HistoricoSolicitacao(s, responsavel, anterior, novo, momento(dia, hora)));
    }

    private void registro(AutorizacaoEntrada a, Usuario porteiro, TipoRegistro tipo, int dia, String hora, String obs) {
        registros.save(new RegistroAcesso(a, porteiro, tipo, momento(dia, hora), obs));
    }

    private void notificar(Usuario u, Solicitacao s, String mensagem, int dia, String hora) {
        Notificacao n = new Notificacao();
        n.setUsuario(u);
        n.setSolicitacao(s);
        n.setMensagem(mensagem);
        n.setCriadaEm(momento(dia, hora));
        notificacoes.save(n);
    }

    private LocalDateTime momento(int dia, String hora) {
        return hoje.plusDays(dia).atTime(LocalTime.parse(hora));
    }
}
