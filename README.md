# Plataforma de contratação de serviços em condomínios residenciais

Código-fonte do protótipo funcional do TCC *Plataforma digital para contratação de serviços em condomínios
residenciais* (Ciência da Computação, Centro Universitário FAESA, 2026).

A aplicação integra **morador, síndico, prestador de serviço, portaria e administrador** em um único fluxo: o
morador solicita o serviço, o síndico aprova e autoriza a entrada do prestador, o prestador aceita e conclui o
serviço, a portaria registra a entrada e a saída e o morador confirma, registra o pagamento e avalia o prestador.

O código implementa a especificação do artigo: os requisitos funcionais **RF01 a RF24**, os requisitos não
funcionais, as regras de negócio **RN01 a RN14** e o modelo de dados com **15 tabelas**.

## Sumário

- [Tecnologias](#tecnologias)
- [Arquitetura em camadas](#arquitetura-em-camadas)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Pacotes e classes](#pacotes-e-classes)
- [Como uma requisição percorre as camadas](#como-uma-requisição-percorre-as-camadas)
- [Ciclo de vida da solicitação](#ciclo-de-vida-da-solicitação)
- [Regras de negócio no código](#regras-de-negócio-no-código)
- [Modelo de dados](#modelo-de-dados)
- [Segurança](#segurança)
- [Decisões de implementação](#decisões-de-implementação)
- [Configuração](#configuração)
- [Testes](#testes)
- [Autores](#autores)

## Tecnologias

| Tecnologia | Uso no código |
|---|---|
| Java 21 (LTS) | Linguagem |
| Spring Boot 4.1 | Base da aplicação e servidor web embutido |
| Spring MVC | Controladores e rotas (pacote `web`) |
| Spring Security | Autenticação por sessão, perfis, BCrypt e proteção contra CSRF (pacote `security`) |
| Spring Data JPA / Hibernate | Mapeamento das entidades e repositórios (pacotes `domain` e `repository`) |
| Thymeleaf | Telas geradas no servidor (`src/main/resources/templates`) |
| Bootstrap 5.3 e Bootstrap Icons | Interface responsiva, servidos localmente (`static/vendor`) |
| MySQL 8 | Banco de dados do perfil `mysql` |
| H2 | Banco em memória do perfil `demo` |
| Lombok | Getters e setters das entidades |
| JUnit 5, Mockito e Spring MockMvc | Testes unitários e de integração |
| JaCoCo | Relatório de cobertura dos testes |
| Maven (wrapper `mvnw`) | Build e dependências |

## Arquitetura em camadas

Cada camada conversa apenas com a camada imediatamente abaixo. As regras de negócio ficam concentradas na camada
de serviço e nas próprias entidades; os controladores só recebem a requisição, chamam o serviço e escolhem a tela.

```mermaid
flowchart TB
    N[Navegador] -->|HTTP + cookie de sessão| S
    subgraph Aplicação Spring Boot
        S[Segurança<br><i>security</i><br>autenticação, perfis, CSRF] --> W
        W[Apresentação<br><i>web</i> + <i>templates</i><br>controladores e telas Thymeleaf] --> SV
        SV[Serviço<br><i>service</i><br>regras de negócio e notificações] --> R
        R[Persistência<br><i>repository</i><br>Spring Data JPA] --> D
        D[Domínio<br><i>domain</i><br>entidades JPA]
    end
    D --> BD[(MySQL ou H2)]
```

| Camada | Pacote | Responsabilidade |
|---|---|---|
| Segurança | `security` | Login, sessão, papéis por perfil e CSRF |
| Apresentação | `web` e `templates/` | Rotas de cada perfil, validação dos parâmetros e escolha da tela |
| Serviço | `service` | Regras de negócio (RN01 a RN14), transações, histórico e notificações |
| Persistência | `repository` | Consultas ao banco por meio de interfaces Spring Data JPA |
| Domínio | `domain` | Entidades das 15 tabelas e regras que dependem só dos próprios dados |

## Estrutura de pastas

```
├── pom.xml                          dependências e plugins (Spring Boot, JaCoCo)
├── mvnw, mvnw.cmd, .mvn/            Maven wrapper (não é preciso instalar o Maven)
├── .github/workflows/ci.yml         GitHub Actions: executa os testes a cada envio de código
├── docs/                            diagramas UML do artigo e capturas de tela
└── src
    ├── main
    │   ├── java/br/edu/faesa/condominio
    │   │   ├── PlataformaServicosApplication.java   classe principal
    │   │   ├── config/        relógio da aplicação e dados iniciais
    │   │   ├── domain/        entidades JPA e enumerações
    │   │   ├── repository/    repositórios Spring Data JPA
    │   │   ├── security/      configuração do Spring Security
    │   │   ├── service/       regras de negócio
    │   │   └── web/           controladores Spring MVC
    │   └── resources
    │       ├── application.properties          configuração comum
    │       ├── application-demo.properties     perfil demo (H2 com dados simulados)
    │       ├── application-mysql.properties    perfil mysql
    │       ├── templates/     telas Thymeleaf, uma pasta por perfil
    │       └── static/        CSS da plataforma, Bootstrap e ícones
    └── test/java/br/edu/faesa/condominio      testes unitários e de integração
```

## Pacotes e classes

### `domain`: entidades

Cada classe é uma entidade JPA mapeada para uma tabela do modelo de dados do artigo.

| Classe | Tabela | O que representa |
|---|---|---|
| `Condominio` | `condominio` | O condomínio e suas regras de horário; `permiteHorario` confere o regimento (RN06) |
| `HorarioPermitido` | `horario_permitido` | Dias e horários em que prestadores podem trabalhar |
| `Bloco` | `bloco` | Bloco ou torre do condomínio |
| `Unidade` | `unidade` | Apartamento, único por bloco e número |
| `Usuario` | `usuario` | Qualquer pessoa que acessa o sistema; a coluna `perfil` define o papel |
| `Prestador` | `prestador` | Dados exclusivos do prestador (1:1 com `usuario`, mesma chave via `@MapsId`); `estaApto` aplica RN02 e RN03 |
| `Categoria` | `categoria` | Tipo de serviço (elétrica, hidráulica...); ligada ao prestador pela tabela `prestador_categoria` |
| `Solicitacao` | `solicitacao` | O pedido de serviço do morador, com a situação atual e os dados da conclusão |
| `AutorizacaoEntrada` | `autorizacao_entrada` | Período de acesso e código único gerados na aprovação; `estaValida` aplica RN07 |
| `RegistroAcesso` | `registro_acesso` | Entradas, saídas e tentativas negadas na portaria (`@Immutable`) |
| `HistoricoSolicitacao` | `historico_solicitacao` | Cada mudança de situação, com responsável e horário (`@Immutable`) |
| `Pagamento` | `pagamento` | Forma e valor pagos, informados pelo morador (sem transação financeira) |
| `Avaliacao` | `avaliacao` | Nota de 1 a 5 e comentário, uma por solicitação |
| `Notificacao` | `notificacao` | Avisos exibidos a cada usuário na plataforma |

`Enums` agrupa as enumerações do domínio: `Perfil`, `SituacaoCadastro`, `StatusSolicitacao`, `Periodo`,
`SituacaoAutorizacao`, `TipoRegistro` e `FormaPagamento`. Cada valor traz o rótulo exibido nas telas.

### `repository`: persistência

Uma interface por entidade, estendendo `JpaRepository`. As consultas são declaradas pelo nome do método (por
exemplo, `findByCondominioAndPerfilAndSituacao`), e o Spring Data gera o SQL.

### `service`: regras de negócio

| Classe | Responsabilidade | Requisitos |
|---|---|---|
| `SolicitacaoService` | Todo o ciclo da solicitação: criar, aprovar, recusar, aceitar, concluir, confirmar, avaliar e cancelar | RF08 a RF20 |
| `AcessoService` | Conferência do código, entrada e saída na portaria e consulta dos registros | RF16, RF17, RF23 |
| `PrestadorService` | Busca de prestadores aptos por categoria e bloqueio pelo síndico | RF07, RF21 |
| `CadastroService` | Solicitação de cadastro e aprovação pelo síndico | RF02, RF03 |
| `CondominioService` | Regras do condomínio e cadastros do administrador | RF04 a RF06 |
| `ConsultaService` | Listas e histórico da unidade (somente leitura) | RF09, RF22 |
| `PainelService` | Indicadores do painel do síndico | RF24 |
| `NotificacaoService` | Notificação na plataforma e, se houver servidor SMTP, por e-mail | RF15 |
| `ArquivoService` | Gravação e leitura das fotos anexadas na conclusão | RF18 |
| `RegraNegocioException` | Exceção lançada quando uma regra é violada; a mensagem é mostrada ao usuário | |
| `Formatos` | Datas, horários e valores no formato brasileiro | |

### `web`: controladores

| Classe | Rota base | Perfil |
|---|---|---|
| `AuthController` | `/login`, `/cadastro` | Público |
| `MoradorController` | `/morador` | Morador |
| `SindicoController` | `/sindico` | Síndico |
| `PrestadorController` | `/prestador` | Prestador |
| `PortariaController` | `/portaria` | Portaria |
| `AdminController` | `/admin` | Administrador |
| `GeralController` | `/notificacoes`, fotos | Todos os autenticados |

Classes de apoio:

- `Acoes`: executa uma ação do serviço e devolve a mensagem de sucesso ou a mensagem da regra violada na tela
  seguinte (padrão Post/Redirect/Get).
- `ModeloGlobal` (`@ControllerAdvice`): coloca em todas as telas o usuário logado, as notificações não lidas e a
  data atual.
- `UsuarioAtual`: carrega a entidade do usuário autenticado a cada requisição.
- `TratamentoErros` (`@ControllerAdvice`): mostra uma tela de erro quando uma regra impede abrir uma página, por
  exemplo, a solicitação de outro morador.

### `security`

- `SecurityConfig`: regras de acesso por rota, login por formulário, logout, BCrypt e CSRF.
- `UsuarioDetailsService`: busca o usuário pelo e-mail no login.
- `UsuarioLogado`: usuário guardado na sessão; o perfil vira o papel `ROLE_<PERFIL>`.

### `config`

- `RelogioConfig`: fornece o `Clock` usado por todas as regras de data e hora (ver
  [Decisões de implementação](#decisões-de-implementação)).
- `DadosDemonstracao` (perfil `demo`): carrega o cenário simulado do artigo, o Residencial Parque das Flores, com
  2 blocos, 64 unidades, 12 moradores, 8 prestadores e 20 solicitações. Todos os dados são fictícios.
- `DadosIniciais` (perfil `mysql`): com o banco vazio, cria o condomínio, as categorias e o primeiro administrador.
- `AbrirNavegador`: abre a tela de login quando a aplicação termina de iniciar, se configurado.

### Telas (`templates/`)

Uma pasta por perfil (`morador/`, `sindico/`, `prestador/`, `portaria/`, `admin/`), mais `login.html`,
`cadastro.html`, `notificacoes.html` e `erro.html`. O arquivo `fragments.html` contém o cabeçalho, o menu e as
mensagens reaproveitados por todas as telas.

## Como uma requisição percorre as camadas

Exemplo: o síndico aprova uma solicitação e autoriza a entrada do prestador (RF11, RF12).

```mermaid
sequenceDiagram
    actor Sindico as Síndico
    participant Sec as SecurityConfig
    participant C as SindicoController
    participant S as SolicitacaoService
    participant R as Repositórios
    participant N as NotificacaoService
    Sindico->>Sec: POST /sindico/solicitacoes/{id}/aprovar (período + token CSRF)
    Sec->>Sec: confere sessão, papel SINDICO e token CSRF
    Sec->>C: aprovar(...)
    C->>S: aprovar(id, síndico, datas, horários)
    S->>R: busca a solicitação do condomínio do síndico
    S->>S: exige situação PENDENTE e valida o período no regimento (RN05, RN06)
    S->>R: salva a AutorizacaoEntrada com código único
    S->>R: muda a situação para APROVADA e grava o histórico
    S->>N: notifica o prestador e o morador
    S-->>C: autorização criada
    C-->>Sindico: redirect para /sindico com o código da autorização
```

Se alguma regra for violada, o serviço lança `RegraNegocioException`, a transação é desfeita e o controlador
devolve a mensagem da regra na tela da solicitação.

## Ciclo de vida da solicitação

As mudanças de situação ficam em `SolicitacaoService` e são gravadas em `historico_solicitacao`.

```mermaid
stateDiagram-v2
    direction LR
    [*] --> PENDENTE: morador solicita
    PENDENTE --> APROVADA: síndico aprova
    PENDENTE --> RECUSADA: síndico recusa
    APROVADA --> ACEITA: prestador aceita
    APROVADA --> RECUSADA_PRESTADOR: prestador recusa
    RECUSADA_PRESTADOR --> PENDENTE: morador indica outro
    ACEITA --> EM_EXECUCAO: entrada na portaria
    EM_EXECUCAO --> CONCLUIDA: prestador conclui
    CONCLUIDA --> FINALIZADA: morador confirma e paga
    PENDENTE --> CANCELADA: morador cancela
    APROVADA --> CANCELADA: morador cancela
    ACEITA --> CANCELADA: morador cancela
    FINALIZADA --> [*]
```

## Regras de negócio no código

| Regra | Descrição | Onde está |
|---|---|---|
| RN01 | Contas de morador e prestador só são ativadas após aprovação do síndico | `CadastroService.aprovar`, `UsuarioLogado.isEnabled` |
| RN02 | Só recebem solicitações prestadores aprovados, ativos e da categoria pedida | `Prestador.estaApto`, `PrestadorService.aptos` |
| RN03 | Contratação exige média ≥ 4,0; com menos de 3 avaliações, o prestador é "novo" e apto | `Prestador.estaApto` |
| RN04 | O prestador bloqueado sai das buscas e tem as autorizações futuras canceladas | `PrestadorService.bloquear` |
| RN05 | Toda solicitação é aprovada pelo síndico antes de chegar ao prestador | `SolicitacaoService.aprovar` |
| RN06 | O período de acesso respeita o regimento interno e dura no máximo 30 dias | `SolicitacaoService.validarPeriodo`, `Condominio.permiteHorario` |
| RN07 | A entrada só é registrada com autorização ativa e dentro do período; a negativa fica registrada | `AutorizacaoEntrada.estaValida`, `AcessoService.validar` |
| RN08 | Saída só com entrada em aberto; registros de acesso não podem ser alterados | `RegistroAcesso` (`@Immutable`), `AcessoService.registrarSaida` |
| RN09 | Se o prestador recusa, a autorização é cancelada e o morador indica outro | `SolicitacaoService.recusarPeloPrestador`, `indicarOutroPrestador` |
| RN10 | O morador só cancela antes da primeira entrada do prestador | `SolicitacaoService.cancelar` |
| RN11 | O morador só solicita e vê serviços da própria unidade | `SolicitacaoService` (verificação em cada operação) |
| RN12 | Uma avaliação por serviço, de 1 a 5, que atualiza a média do prestador | `SolicitacaoService.avaliar`, `Prestador.registrarAvaliacao` |
| RN13 | O pagamento é apenas registrado (forma e valor), sem transação financeira | `SolicitacaoService.confirmarConclusao` |
| RN14 | A garantia informada na conclusão aparece no histórico da unidade | `Solicitacao.getGarantiaAte`, `ConsultaService.historicoDaUnidade` |

## Modelo de dados

São 15 tabelas: as 14 entidades do pacote `domain` e a tabela de associação `prestador_categoria`. As tabelas são
criadas pelo Hibernate a partir das anotações JPA. Principais relacionamentos:

```mermaid
erDiagram
    CONDOMINIO ||--o{ BLOCO : possui
    CONDOMINIO ||--o{ HORARIO_PERMITIDO : define
    CONDOMINIO ||--o{ USUARIO : tem
    BLOCO ||--o{ UNIDADE : possui
    UNIDADE ||--o{ USUARIO : "mora (morador)"
    USUARIO ||--o| PRESTADOR : "é (prestador)"
    PRESTADOR }o--o{ CATEGORIA : "atende (prestador_categoria)"
    UNIDADE ||--o{ SOLICITACAO : recebe
    USUARIO ||--o{ SOLICITACAO : "solicita (morador)"
    PRESTADOR ||--o{ SOLICITACAO : executa
    CATEGORIA ||--o{ SOLICITACAO : classifica
    SOLICITACAO ||--o{ AUTORIZACAO_ENTRADA : gera
    AUTORIZACAO_ENTRADA ||--o{ REGISTRO_ACESSO : registra
    SOLICITACAO ||--o{ HISTORICO_SOLICITACAO : registra
    SOLICITACAO ||--o| PAGAMENTO : tem
    SOLICITACAO ||--o| AVALIACAO : recebe
    USUARIO ||--o{ NOTIFICACAO : recebe
```

O dicionário de dados completo, com os campos de cada tabela, está no Anexo C do artigo.

## Segurança

- **Autenticação por sessão** (Spring Security): as páginas são geradas no servidor e o navegador guarda apenas o
  cookie de sessão, que expira após 30 minutos sem atividade. Senhas são gravadas com hash **BCrypt**.
- **Controle de acesso por perfil** (RBAC): em `SecurityConfig`, cada área (`/morador/**`, `/sindico/**`,
  `/prestador/**`, `/portaria/**`, `/admin/**`) exige o papel correspondente. Além disso, os serviços conferem se o
  registro pertence ao usuário ou ao condomínio dele (menor privilégio).
- **CSRF**: o token do Spring Security é incluído automaticamente em todos os formulários Thymeleaf.
- **Registros imutáveis**: `RegistroAcesso` e `HistoricoSolicitacao` usam `@Immutable`, então o Hibernate não
  altera um registro já gravado.
- **LGPD**: consentimento no cadastro, coleta mínima de dados e documento do prestador mascarado na portaria
  (`Prestador.getDocumentoMascarado`).
- **Upload**: `ArquivoService` aceita apenas JPG, PNG e WEBP, grava com nome aleatório (UUID) e valida o caminho
  na leitura, impedindo acesso a arquivos fora da pasta de fotos.

JWT e OAuth 2.0 não foram usados porque não há API REST; ficam para uma futura API para aplicativos móveis, como
discutido no artigo.

## Decisões de implementação

- **Relógio injetável**: nenhuma regra chama `LocalDateTime.now()` diretamente; todas recebem o `Clock` de
  `RelogioConfig`. No perfil `demo`, o relógio começa em 19/10/2026 às 09:40, a data do cenário simulado, e avança
  em tempo real, de modo que as regras de horário (RN06, RN07) se comportam igual em qualquer dia. Nos testes
  unitários, o relógio é fixo.
- **Regras nas entidades quando possível**: o que depende só dos dados da própria entidade (`Prestador.estaApto`,
  `AutorizacaoEntrada.estaValida`, `Condominio.permiteHorario`) fica nela e é testado sem banco de dados.
- **Uma exceção para regras de negócio**: `RegraNegocioException` carrega a mensagem que o usuário vê. Os
  serviços são `@Transactional`, então qualquer violação desfaz a operação inteira.
- **Histórico e notificação centralizados**: toda mudança de situação passa pelo método `mudarStatus` de
  `SolicitacaoService`, que grava o histórico; em seguida o serviço notifica os envolvidos.
- **Injeção por construtor** em serviços e controladores, o que facilita os testes com Mockito.
- **Nomes em português**, seguindo os termos do artigo (solicitação, prestador, autorização de entrada).

## Configuração

| Arquivo | Conteúdo |
|---|---|
| `application.properties` | Configuração comum: porta, tempo de sessão, tamanho máximo de upload, prefixo do código de autorização e e-mail desativado por padrão. O perfil padrão é `demo` |
| `application-demo.properties` | Banco H2 em memória (modo compatível com MySQL), recriado a cada inicialização com os dados simulados, e data inicial do relógio |
| `application-mysql.properties` | Conexão com MySQL 8 lida das variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` |

## Testes

São 45 testes, executados com o Maven wrapper:

```bash
./mvnw test      # executa os testes
./mvnw verify    # testes e relatório de cobertura em target/site/jacoco/index.html
```

| Tipo | Classe | O que verifica |
|---|---|---|
| Unitário | `RegrasDominioTest` | Prestador apto, média mínima, bloqueio, validade da autorização e regimento (CT01, CT04, CT06) |
| Unitário | `SolicitacaoServiceTest` | Período de acesso, cancelamento, avaliação única e recusa do prestador (CT03, CT05, CT06, CT07) |
| Unitário | `AcessoEPrestadorServiceTest` | Entrada negada e registrada, saída e bloqueio de prestador (CT02, CT04) |
| Unitário | `CadastroECondominioServiceTest` | Cadastro, aprovação, regras do condomínio, administração e upload de fotos |
| Integração | `FluxoIntegracaoTest` | Fluxo completo pelas rotas HTTP, permissões por perfil, CSRF e registros de acesso (CT08 a CT12) |
| Integração | `TelasIntegracaoTest` | Telas de cada perfil e ações do síndico, do morador e do administrador |

Os testes unitários usam JUnit 5 e Mockito, sem banco de dados. Os de integração sobem a aplicação no perfil `demo`
(H2 com os dados simulados) e fazem as requisições com Spring MockMvc. A cobertura de linhas nas classes de serviço é de cerca de 88%
(JaCoCo). Os códigos CT01 a CT12 correspondem aos casos de teste do Anexo A do artigo.

## Autores

| | |
|---|---|
| **Emanuel Siqueira Lannes** | Graduando em Ciência da Computação, Centro Universitário FAESA |
| **Henrique Risciere** | Graduando em Ciência da Computação, Centro Universitário FAESA |
| **Prof. Dr. Wesley Pereira da Silva** | Orientador, Centro Universitário FAESA |

Projeto desenvolvido como Trabalho de Conclusão de Curso, para fins acadêmicos. Todos os dados de demonstração são
fictícios.
