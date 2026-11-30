# EventIF — Divisão do trabalho (Nayra e Julia)

Prazo: **03/12/2026** (tag `final` no repositório, vídeo de até 10 min, README e link enviado pelo ambiente da disciplina).
Este arquivo é de trabalho. Pode ficar no repositório ou ser apagado antes da entrega.

## 1. Como a divisão foi feita

| | Nayra | Julia |
|---|---|---|
| **Tema** | Acesso, segurança, admin e inscrição | Organizador, vitrine pública e certificado |
| **RF** | 01, 02, 03, 04, 10, 11, 12, 13 | 05, 06, 07, 08, 09, 14 |
| **RN** | 01, 03, 04, 05, 06 | 02 (evento e atividade), 07 |
| **RS** | 01, 02, 03, 04, 06, 07 | 05 (403 ao trocar o id na URL) |
| **Telas** (nº do PDF) | 3 (login e cadastro), 2 (detalhes), 4 (minhas inscrições), 10 (categorias e usuários) | 1 (home), 5 (certificado), 6, 7, 8, 9 (área do organizador) |
| **Entrega** | Dockerfile e docker-compose, seed de usuários e categorias | README, seed de eventos e atividades |
| **Extra** | EX02 (horários sobrepostos) | EX04 (testes JUnit) |
| **Esforço** (estimativa grosseira) | ~24h fora a Fase 0 | ~23,5h fora a Fase 0 |

- **Nayra:** carrega o conceito mais difícil (Spring Security) e as regras de inscrição, com menos volume de tela.
- **Julia:** carrega o maior volume de CRUD e telas, mais as regras de datas e de dono do evento.
- Cada uma tem uma regra de "dono do registro" para explicar na arguição: Julia (RS05, evento) e Nayra (RS06, inscrição).
- Se preferirem trocar os blocos, a estrutura continua valendo. Só troquem os nomes.

## 2. Combinados (ler antes de codar)

### 2.1 URLs e perfis (a `SecurityConfig` é de Nayra)

| Padrão de URL | Quem acessa | Dono do controller |
|---|---|---|
| `/`, `/eventos/**`, `/cadastro`, `/login`, `/css/**`, `/js/**` | público | os dois |
| `/organizador/**` | ORGANIZADOR | Julia |
| `/admin/**` | ADMIN | Nayra |
| `/inscricoes/**` | PARTICIPANTE | Nayra |
| `/certificados/**` | PARTICIPANTE | Julia |
| qualquer outra | logado | — |

`/eventos/**` é público (RS04). Por isso inscrição e certificado **não** podem ficar sob esse prefixo.

Endpoints combinados:
- `POST /inscricoes` com o parâmetro `atividadeId`.
- `POST /inscricoes/{id}/cancelar`.
- `GET /inscricoes` (Minhas inscrições).
- `GET /certificados/{eventoId}`.
- `GET /organizador/eventos` e `/organizador/eventos/{id}/atividades`.
- `GET /organizador/atividades/{id}/inscritos`.

### 2.2 Convenções de código

- **Camadas (RT01):** controller → service → repository. Controller não tem regra de negócio.
- **Pacote raiz:** definido no Initializr (sugestão: `br.edu.ifce.eventif`), com subpacotes `config`, `controller`, `service`, `repository`, `model`, `exception`.
- **Erro de regra de negócio:** o service lança `BusinessException(mensagem)`. O controller captura e faz `redirectAttributes.addFlashAttribute("erro", msg)`. Os casos de cada regra e as mensagens exatas estão na seção 9.
  - **Exceção, usada pelas duas:** quando o erro vem de um formulário (cadastro, categoria, evento, atividade), ele volta na mesma página, sem redirect, para não perder o que foi digitado: `erros.rejectValue(campo, ...)` se pertence a um campo, ou `erros.reject(...)` no topo do formulário.
- **Sucesso:** `addFlashAttribute("sucesso", msg)`. O layout já exibe os dois.
- **403:** `AccessDeniedException` não pode ser capturada por handler global. Ela precisa chegar ao Spring Security e virar 403.
- **Usuário logado:** o controller recebe `Principal`/`Authentication` e passa `principal.getName()` (o email) ao service. Nunca vem de campo de formulário (RS06).
- **Formulários POST:** sempre com `th:action` (o token CSRF entra sozinho).
- **Validação:** Bean Validation no objeto do form (`@NotBlank`, `@Email`, `@Positive`) e `th:errors` por campo.

### 2.3 Usuários de teste do seed (só para desenvolvimento)

| Perfil | Email | Senha |
|---|---|---|
| ADMIN | `admin@eventif.com` | `admin123` |
| ORGANIZADOR | `organizador@eventif.com` | `org123` |
| PARTICIPANTE | `participante@eventif.com` | `part123` |

- `SeedUsuarios` (Nayra) roda com `@Order(1)`; `SeedEventos` (Julia) roda com `@Order(2)`.
- Os dois seeds só criam o dado se ele ainda não existir.
- **Cada usuário tem um único perfil**, como na matriz de acesso do PDF (Organizador e Admin não se inscrevem). Conceder ORGANIZADOR **substitui** PARTICIPANTE, e retirar ORGANIZADOR devolve PARTICIPANTE. Por isso cada usuário do seed tem só o perfil da tabela.

### 2.4 Métodos de repository (fechar na Fase 0)

| Repository | Métodos |
|---|---|
| `UsuarioRepository` | `findByEmail`, `existsByEmail`, `findAllByOrderByNomeAscIdAsc` (N4), `contarEventosOrganizados` (N4), `buscarComTrava` (N7, `PESSIMISTIC_WRITE`) |
| `PerfilRepository` | `findByNome` |
| `EventoRepository` | `Page<Evento> findByStatus(StatusEvento, Pageable)`, `Page<Evento> findByStatusAndCategoriaId(StatusEvento, Long, Pageable)`, `List<Evento> findByOrganizadorEmail(String, Sort)` |
| `CategoriaRepository` | `existsByNomeIgnoreCase`, `existsByNomeIgnoreCaseAndIdNot`, `listarComTotalDeEventos`, `contarEventos` (N4) |
| `AtividadeRepository` | `findByEventoIdOrderByInicioAsc(Long)`, `buscarComTrava` (N5, `PESSIMISTIC_WRITE`) |
| `InscricaoRepository` | `countByAtividadeId`, `existsByUsuarioIdAndAtividadeId`, `findByUsuarioEmail`, `findByIdAndUsuarioEmail`, `findByAtividadeId`, `findByAtividadeEventoIdAndUsuarioEmailAndPresenteTrueOrderByAtividadeInicioAsc` (J6, com as atividades em ordem), `findByAtividadeIdOrderByUsuarioNomeAscIdAsc` (J5), `findByUsuarioEmailOrderByAtividadeInicioAscIdAsc` e `findByUsuarioEmailAndAtividadeEventoId` (N5), `findAtividadesEmConflito` e `findAtividadesQuePodemConflitar` (N7). `findByUsuarioEmail` e `findByAtividadeId` hoje só são usados nos testes. |

### 2.5 Git

- Branches `feature/<quem>-<assunto>` e PR para `main`. Quem não escreveu o código revisa.
- Commits pequenos e com mensagem clara. As duas precisam ter commits (conta na nota).
- Arquivos com dono, que só o dono altera: `SecurityConfig` e o fragment de menu (Nayra).
- Arquivos compartilhados (entidades, `pom.xml`, `application.yml`): avisem a outra antes de mexer e façam PR pequeno.
- Definição de pronto de uma tarefa: funciona na tela, a regra está no service, a mensagem de erro é clara, a validação está no form e o PR foi revisado.

---

## 3. Fase 0: as duas, 24 e 25/11

Os dois blocos abaixo são feitos em paralelo e revisados uma pela outra. Ninguém começa tarefa de feature antes de a Fase 0 estar na `main`.

### Nayra (~3,5h)
- [x] Projeto Maven com Java 21 e **Spring Boot 3.5.16** (o Initializr só oferece 4.x hoje e o PDF exige 3.x, então o `pom.xml` foi escrito à mão e só o Maven Wrapper veio do Initializr). Dependências: Web, Thymeleaf, Data JPA, Security, Validation, PostgreSQL, `thymeleaf-extras-springsecurity6`, e H2 só nos testes. Pacote raiz `br.edu.ifce.eventif`.
- [x] `.gitignore` e branch local renomeado para `main`.
- [x] **Primeiro commit e push para `origin/main`. Só depois disso Julia consegue começar.**
- [x] `application.yml` com `DB_URL`, `DB_USER` e `DB_PASSWORD` e padrões de desenvolvimento. O banco do compose usa a porta **5432** no host. Se ela estiver ocupada na máquina de quem for rodar, troque a porta no compose (por exemplo `5433:5432`) e ajuste o `DB_URL`.
- [x] `docker-compose.yml` só com o banco (`docker compose up -d db`). A tarefa N6 acrescenta o serviço da aplicação.
- [x] Entidades `Usuario`, `Perfil` e `Categoria` e os repositories `UsuarioRepository`, `PerfilRepository` e `CategoriaRepository`. A `@OneToMany` de `Categoria` com `Evento` ficou de fora, porque `Evento` é de Julia (ver o item dela abaixo).
- [x] `BusinessException` e o layout com fragments (head, menu com `sec:authorize`, mensagens `sucesso` e `erro`, rodapé) em `templates/fragments/layout.html`, com instruções de uso no topo do arquivo — RI01.
- [x] Provisórios para o projeto subir: `SecurityConfig` que **libera todas as rotas** (N1 substitui), `HomeController` e `index.html` (J2 substitui) e um teste que sobe o contexto com H2 (`./mvnw test`).

### Julia (~3h)
- [x] Enums `StatusEvento` e `TipoAtividade` com `@Enumerated(EnumType.STRING)`.
- [x] Entidades `Evento`, `Atividade` e `Inscricao`: relacionamentos do PDF, restrição única (`usuario_id`, `atividade_id`) em `Inscricao`. Tipos de data: `LocalDate` em `Evento.dataInicio` e `dataFim`; `LocalDateTime` em `Atividade.inicio` e `fim` e em `Inscricao.dataHora` (ver decisão 1 da seção 9).
- [x] Em `Categoria` (que já existe, é de Nayra), acrescentar `@OneToMany(mappedBy = "categoria") List<Evento> eventos`, junto com a entidade `Evento`. Há um TODO na classe. `Usuario` também já existe, para o `@ManyToOne` do organizador.
- [x] Repositories `EventoRepository`, `AtividadeRepository` e `InscricaoRepository` com os métodos da seção 2.4.
- [x] Esqueleto do `README.md` (seções exigidas pelo PDF, ainda vazias).

### As duas
- [x] Revisar as entidades uma da outra (PR cruzado).
- [x] Confirmar a seção 2 deste arquivo. Ajustem o que quiserem e commitem.

### Como rodar em desenvolvimento

Pré-requisitos: Java 21 e Docker (o seu usuário precisa ter permissão no Docker).

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d db   # PostgreSQL em localhost:5432 (banco, usuário e senha: eventif)
./mvnw spring-boot:run      # aplicação em http://localhost:8080  (no Windows: mvnw.cmd)
./mvnw test                 # testes com H2, não precisam do PostgreSQL
```

Para usar outro banco, defina `DB_URL`, `DB_USER` e `DB_PASSWORD`.

Tudo no Docker (como o professor vai rodar): `docker compose up --build` e abrir `http://localhost:8080`. Não rode junto com o `./mvnw spring-boot:run`, porque os dois usam a porta 8080 (ou suba com `APP_PORT=8081`).

O `docker-compose.yml` sozinho **não publica a porta do banco** no computador (a aplicação usa `db:5432` na rede interna), para não brigar com um PostgreSQL instalado na máquina do professor. Por isso, no desenvolvimento, o banco sobe com o `docker-compose.dev.yml` junto, como no comando acima.

---

## 4. Tarefas de Nayra

Ordem de execução: N1 → N2 → N3 → N4 → N5 → N6 → N7. **N1 e N3 destravam os testes de Julia**; a meta é 26/11.

### N1. Segurança base — RS01, RS02, RS03, RS04, RS07 (~4h)
- [x] `SecurityConfig` definitivo com `SecurityFilterChain`: `formLogin` com `/login` própria (campos `email` e `senha`), logout por POST, regras da tabela 2.1 (mais `/error` e `/favicon.ico` públicos) e `anyRequest().authenticated()`.
- [x] Bean `BCryptPasswordEncoder` (RS03).
- [x] `UsuarioDetailsService` (RS02): carrega pelo email normalizado (trim e minúsculas), conta inativa é recusada e os nomes dos perfis viram authorities.
- [x] Página de login (`LoginController` e `login.html`), com mensagens de senha errada (`?erro`), conta desativada (`?inativo`) e logout (`?logout`). Quem já está logado é mandado para `/`. Foi feita aqui e não na N2, porque o `formLogin` precisa dela.
- [x] Páginas `error/403.html`, `error/404.html` e `error.html` (genérica). Não há handler global capturando `AccessDeniedException`.
- [x] Menu com `sec:authorize` (RS07) conferido para os quatro perfis.
- [x] Testes em `SegurancaTests` (17): matriz de acesso por perfil, menu por perfil, login certo e errado, email com maiúsculas, conta inativa, BCrypt e logout.
- **Pronto quando:** visitante em `/organizador/eventos` vai para o login. PARTICIPANTE na mesma URL recebe 403. Cada perfil vê só o seu menu. ✔ Verificado nos testes e na aplicação rodando.

### N2. Conta — RF01, RF02, RN01 (~2h)
- [x] `dto/CadastroForm` com `@NotBlank`, `@Email` e `@Size` (mínimo 6 na senha), mais tamanhos máximos: nome 100, email 150 e senha 72 **bytes**, que é o limite do BCrypt (`@TamanhoMaximoEmBytes`, validação própria: o `@Size` conta caracteres, e letra acentuada ocupa 2 bytes). Sem esses máximos, as entradas longas viravam erro 500.
- [x] `UsuarioService.cadastrar`: RN01 (email duplicado, inclusive com maiúsculas diferentes, lança `BusinessException`), senha com BCrypt, perfil PARTICIPANTE e `ativo = true`. Cadastros simultâneos com o mesmo email são barrados pela restrição `unique` e mostram a mesma mensagem.
- [x] `UsuarioService.normalizarEmail`: usado no cadastro e no login, para os dois compararem igual.
- [x] `CadastroController` e `cadastro.html` com `th:object`/`th:field` e erros por campo (RI02). Email repetido aparece no campo, sem redirect, para não perder o que foi digitado, e junto com os erros dos outros campos (`UsuarioService.emailEmUso`).
- [x] O mínimo de 6 na senha é um `@Pattern`, não `@Size(min = 6)`, para a senha vazia mostrar só "Campo obrigatório." em vez de duas mensagens. A senha nunca volta preenchida. Sucesso vai para `/login` com flash (RI03).
- [x] Testes: `UsuarioServiceTests` (4) e `CadastroTests` (14).
- **Pronto quando:** email repetido mostra mensagem clara, cadastro leva ao login com mensagem de sucesso e usuário inativo não entra. ✔ Verificado nos testes.

### N3. Seed de usuários e categorias — RT04 (parte) (~1h)
- [x] `SeedUsuarios` (`config/`, `CommandLineRunner` com `@Order(1)`): os 3 perfis, os 3 usuários da tabela 2.3 (um perfil cada, senha com BCrypt) e as categorias "Semana de Curso" e "Congresso". É idempotente: perfis e usuários só são criados se não existirem, e as categorias só entram com a tabela vazia.
- [x] Constantes públicas para o `SeedEventos` da Julia usar: `SeedUsuarios.EMAIL_ORGANIZADOR`, `EMAIL_PARTICIPANTE`, `CATEGORIA_SEMANA` e `CATEGORIA_CONGRESSO`.
- [x] Testes em `SeedUsuariosTests` (6), incluindo rodar o seed duas vezes sem duplicar e login com os três usuários.
- [ ] Passar a Julia as credenciais finais para o README. São as da tabela 2.3, sem mudança.

### N4. Administração — RF03, RF04, tela 10 (~5h)
- [x] `CategoriaService` com CRUD completo e `dto/CategoriaForm` (`@NotBlank` e `@Size(max = 100)` no nome). Tela `admin/categorias` com a tabela e o formulário na mesma página (novo e edição), mais a coluna de quantos eventos cada categoria tem.
- [x] Nome de categoria repetido, sem diferenciar maiúsculas, aparece como erro no campo.
- [x] Exclusão de categoria com eventos bloqueada com `BusinessException` (em vez de erro 500 da chave estrangeira).
- [x] `admin/usuarios`: lista com nome, email, perfil e situação. Botão "Tornar organizador" ou "Retirar organizador" conforme o perfil; ADMIN não tem botão.
- [x] Regras no `UsuarioService`: conceder troca PARTICIPANTE por ORGANIZADOR, retirar volta a PARTICIPANTE e o perfil ADMIN não muda (nem por POST forjado). Organizador com eventos não perde o perfil, porque os eventos ficariam sem ninguém para encerrar. Participante com inscrições não vira organizador, porque `/inscricoes` e `/certificados` são só de PARTICIPANTE: ele perderia o acesso a elas e aos certificados, não conseguiria cancelar, e as inscrições continuariam ocupando vagas (achado da revisão de 29/11). A promoção trava a linha do usuário, com a mesma trava da inscrição (EX02).
- [x] A troca de perfil vale a partir do próximo login da pessoa (o perfil fica guardado na sessão). A mensagem de sucesso avisa isso. Para a sessão antiga não abrir brecha, o `InscricaoService.inscrever` confere no banco se a pessoa ainda é PARTICIPANTE.
- [x] Testes: `AdminCategoriaTests` (10) e `AdminUsuarioTests` (12).
- **Atenção:** quem vira organizador deixa de acessar `/inscricoes` e `/certificados` (só PARTICIPANTE acessa). As inscrições continuam no banco e voltam a aparecer se o perfil for retirado.

### N5. Inscrições — RF10, RF11, RF12, RF13, RN03–RN06, RS06 (~8,5h)
- [x] **RF10** `GET /eventos/{id}` (`EventoPublicoController`, `eventos/detalhe.html`): só evento PUBLICADO (rascunho, encerrado e id inexistente dão 404). Lista as atividades com vagas restantes (`vagas − countByAtividadeId`). Botão "Inscrever-se" só para PARTICIPANTE; some quando a atividade está esgotada, já começou ou a pessoa já está inscrita ("Você está inscrito"). Visitante vê convite para entrar ou criar conta.
- [x] **RF11** `InscricaoService.inscrever(email, atividadeId)`, nesta ordem:
  - [x] Atividade inexistente: mensagem e volta para a home.
  - [x] RN03: evento PUBLICADO (POST forjado em rascunho ou encerrado é recusado).
  - [x] Regra auxiliar: atividade que já começou não aceita inscrição.
  - [x] RN04: sem inscrição duplicada; a violação da restrição única (duplo clique) vira a mesma mensagem.
  - [x] RN05: vagas esgotadas. `AtividadeRepository.buscarComTrava` usa `@Lock(PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`).
  - [x] Mensagem de cada regra igual à seção 9. Sucesso e erro voltam para a página do evento.
- [x] **RF12** `POST /inscricoes/{id}/cancelar`: `findByIdAndUsuarioEmail` (RS06). Inscrição de outra pessoa ou inexistente dá 403. RN06: só antes do início. Cancelar apaga o registro (decisão 2).
- [x] **RF13** `GET /inscricoes` (`inscricoes/lista.html`): só as do usuário logado, em ordem de início, com presença (Sim, Não, Aguardando: "Não" só depois do evento encerrado; "Evento cancelado" quando o evento foi cancelado). Botão Cancelar só antes do início. Link para `/certificados/{eventoId}` quando o evento está ENCERRADO e houve presença.
- [x] Testes: `InscricaoTests` (19) e `InscricaoConcorrenciaTests` (2: seis pessoas na última vaga e duplo clique, com threads de verdade). Sem a trava, o teste de concorrência falha.
- [x] Conferido também no PostgreSQL: inscrever, duplicada, minhas inscrições e cancelar.
- **Pronto quando:** não existe forma de ver ou cancelar a inscrição de outro usuário, nem de inscrever em RASCUNHO, duplicado ou sem vaga. ✔ Verificado nos testes.

### N6. Docker — critério README e execução (~2h)
- [x] `Dockerfile` multi-stage: build com `eclipse-temurin:21-jdk` e o Maven Wrapper (mesma versão do Maven do desenvolvimento), execução com `eclipse-temurin:21-jre`, sem root. As dependências ficam numa camada própria, então mudar só o código não baixa tudo de novo. Os testes não rodam no build da imagem.
- [x] `.dockerignore`: `target/`, `.git/`, IDE, logs e `.env` ficam fora da imagem.
- [x] `docker-compose.yml` com `db` e `app`: volume do banco, `healthcheck` com `pg_isready`, `depends_on` com `condition: service_healthy`, variáveis `DB_URL`/`DB_USER`/`DB_PASSWORD` apontando para `db:5432`. Porta da aplicação trocável por `APP_PORT`, sem editar o arquivo.
- [x] A porta do banco não é publicada no `docker-compose.yml`, só no `docker-compose.dev.yml` (desenvolvimento). Testado subindo a pilha com a 5432 do host ocupada (achado da revisão de 28/11: com PostgreSQL instalado na máquina, o `docker compose up` falhava com "port is already allocated").
- [x] Fuso `America/Sao_Paulo` nos dois containers. O container vem em UTC, e sem isso o "agora" das regras RN06 e "atividade já começou" ficaria 3 horas adiantado.
- [x] Testado em um clone limpo: build (~45s na primeira vez), subida com o banco esperando o healthcheck, seed, login como admin, processo rodando como usuário `eventif`, horário em -03:00, e dados mantidos depois de `down` e `up`.
- [ ] Passar a Julia as instruções para o README (J9): seção "Como executar (com Docker)" e "Variáveis de ambiente".

### N7. Extra EX02 — sem horários sobrepostos (~1,5h)
- [x] Query de sobreposição (`InscricaoRepository.findAtividadesEmConflito`): atividades do usuário com `inicio < novoFim AND fim > novoInicio`. Vale entre eventos diferentes. Horários que só encostam (uma termina 10:00, outra começa 10:00) não conflitam.
- [x] Chamada no `InscricaoService.inscrever`, depois do RN05, com `BusinessException` que cita a atividade conflitante e o horário dela.
- [x] Só contam inscrições de eventos PUBLICADOS: um evento encerrado antes da hora não acontece mais e não ocupa a agenda. A página do evento carrega só as inscrições que ainda podem conflitar (evento publicado e atividade não terminada).
- [x] Trava na linha do usuário (`UsuarioRepository.buscarComTrava`, `PESSIMISTIC_WRITE`): sem ela, duas abas inscrevendo a mesma pessoa em duas atividades conflitantes passariam as duas, porque a trava da N5 é por atividade. Ordem das travas: usuário e depois atividade (sem deadlock).
- [x] Página do evento avisa "Horário em conflito com ..." e esconde o botão "Inscrever-se" dessa atividade.
- [x] Testes: `ConflitoHorarioTests` (9) e um teste novo em `InscricaoConcorrenciaTests` (duas abas, 5 rodadas). Sem a trava do usuário, ele falha.
- [x] Conferido no PostgreSQL: aviso na página, POST forjado recusado com a mensagem, `for no key update` na linha do usuário.
- **Limite conhecido:** se o organizador mudar o horário de uma atividade depois das inscrições (J4), pode surgir conflito entre inscrições que já existem. A regra vale no momento da inscrição.
---

## 5. Tarefas de Julia

Ordem de execução: J2 → J3 → J4 → J5 → J6 → J7 → J8 → J9. J2 e J3 não dependem de login, então podem começar já.

### J2. Home pública — RF09, tela 1 (~3h)
- [x] `EventoService.listarPublicados(categoriaId, pageable)` usando `findByStatus` e `findByStatusAndCategoriaId` (com `@EntityGraph` na categoria, para não fazer uma consulta por card).
- [x] `GET /` com paginação (`page`, tamanho em `eventif.home.tamanho-pagina`, padrão 6), ordenada por data de início, select de categorias e botões de página que preservam o filtro.
- [x] Cards com título, local, datas e categoria. Link para `/eventos/{id}`.
- [x] Testes em `HomeTests` (6): só PUBLICADOS, conteúdo do card, filtro, paginação com filtro, lista vazia e página negativa.
- **Pronto quando:** só aparecem eventos PUBLICADOS, o filtro funciona entre páginas e a página inicial não exige login. ✔ Verificado nos testes.

### J3. Eventos do organizador — RF05, RF06, RN02 (evento), RS05, telas 6 e 7 (~6h)
- [x] `dto/EventoForm` com `@NotBlank titulo`, `@NotNull dataInicio`, `dataFim` e `categoriaId`, mais tamanhos máximos iguais às colunas. O form não tem status nem organizador, então um POST forjado com esses campos é ignorado.
- [x] `OrganizadorEventoController` em `/organizador/eventos`: lista (tela 6) só com os eventos do organizador logado, `novo`, `{id}/editar` (tela 7) e os POSTs `{id}`, `{id}/publicar`, `{id}/encerrar` e `{id}/excluir`.
- [x] O evento nasce em RASCUNHO e o organizador vem da sessão (`principal.getName()`).
- [x] **RS05:** `EventoService.buscarDoOrganizador(id, email)`: evento de outro organizador lança `AccessDeniedException` (403) e id inexistente lança `RecursoNaoEncontradoException` (404). Todos os endpoints com `{id}` passam por ele, inclusive o POST de edição com formulário inválido. **J4 e J5 devem usar o mesmo método.**
- [x] RN02: `dataFim ≥ dataInicio` (evento de um dia é aceito). Ao editar as datas, as atividades já cadastradas são revalidadas. Erros de regra aparecem no topo do formulário, sem perder o que foi digitado.
- [x] **RF06** publicar (RASCUNHO → PUBLICADO) e encerrar (PUBLICADO → ENCERRADO). Transição inválida lança `BusinessException` com a mensagem da seção 9. A lista só mostra os botões válidos para cada status.
- [x] Encerrar só a partir do último dia do evento (`dataFim`), e novo status **CANCELADO** (PUBLICADO → CANCELADO, botão "Cancelar evento") só antes do início da primeira atividade (decisão 6 da seção 9). Evento cancelado sai da home, fica congelado como o encerrado e não tem certificado. Entre os dois (evento em andamento), a lista mostra "Encerrar a partir de dd/MM/yyyy". (Decisão da revisão de 29/11, feita por Nayra.)
- [x] Criar evento confere no banco se a pessoa ainda é ORGANIZADOR, com a trava do usuário: quem teve o perfil retirado com a sessão aberta não cria evento (decisão da revisão de 29/11, feita por Nayra).
- [x] Excluir só em RASCUNHO (as atividades saem junto, por cascade).
- [x] Evento ENCERRADO não pode ser editado (`buscarParaEdicao`), porque os certificados (RN07) saem dele. O botão "Editar" some da lista e a URL direta volta para a lista com mensagem.
- [x] Publicar exige pelo menos uma atividade, para não aparecer na home um evento sem nada em que se inscrever. Com a J4, as atividades são cadastradas pela tela 8.
- [x] O botão "Atividades" da lista entrou com a J4.
- [x] Testes em `OrganizadorEventoTests` (15): lista por dono, criação em RASCUNHO com campos forjados ignorados, validação por campo, RN02 (fim antes do início, evento de um dia, encolher o período com atividade fora), edição, publicar/encerrar, publicar sem atividade, editar encerrado, transições inválidas, excluir, 403 em todas as rotas e 404 para id inexistente. As regras de data e de perfil ficam em `RegrasDeDatasTests` (11, de Nayra): encerrar antes e no último dia, cancelar antes e depois do início, cancelar rascunho, evento cancelado congelado e fora da agenda, presença antes e depois do início e organizador rebaixado com a sessão aberta.
- **Pronto quando:** trocar o id na URL por um evento de outro organizador dá 403 em ver, editar, excluir, publicar e encerrar. ✔ Verificado nos testes. (Ver o evento = página de atividades, que vem na J4.)

### J4. Atividades — RF07, RN02 (atividade), tela 8 (~4h)
- [x] `/organizador/eventos/{id}/atividades`: lista, criar, editar e excluir (`OrganizadorAtividadeController` e `AtividadeService`). A lista mostra inscritos / vagas de cada atividade e é também a página "ver o evento". Editar e excluir ficam em `/organizador/atividades/{id}/editar`, `POST /organizador/atividades/{id}` e `/{id}/excluir`.
- [x] Form (`dto/AtividadeForm`): `@NotBlank titulo` e `ministrante`, `tipo` (select do enum), `@Positive vagas` e `cargaHoraria`, `inicio` e `fim` com `datetime-local`, tamanhos máximos iguais às colunas. O form não tem evento, então um `eventoId` forjado no POST é ignorado.
- [x] RN02: `fim > inicio` e ambos dentro de `[evento.dataInicio, evento.dataFim]`, com as mensagens da seção 9.
- [x] A carga horária não pode passar da duração da atividade, arredondada para cima (30 min aceita 1 h; 1h30 aceita até 2 h). Pode ser menor, para descontar intervalos. Vale ao criar e ao editar, porque mudar o horário pode deixar a carga acima do limite. Motivo: ela vai para o certificado (RN07), que não pode mostrar mais horas do que a atividade durou (decisão de 30/11, feita por Nayra).
- [x] Dono do evento verificado pelo método de J3 (RS05). `AtividadeService.buscarDoOrganizador(id, email)` parte do evento da atividade: id inexistente dá 404 e atividade de outro organizador dá 403. **J5 deve usar este método.**
- [x] Devolver o botão "Atividades" na lista de eventos (`organizador/eventos/lista.html`).
- [x] Bloquear criar, editar e excluir atividade de evento ENCERRADO (usar `EventoService.buscarParaEdicao`). A lista de um evento encerrado abre só para leitura.
- [x] Bloquear reduzir `vagas` abaixo do número de inscritos e excluir atividade que já tem inscrições (`BusinessException`). A atividade é travada com `AtividadeRepository.buscarComTrava` (a mesma trava da inscrição, N5) antes de contar os inscritos, para uma inscrição simultânea não causar erro 500 nem deixar mais inscritos que vagas. Testado em `AtividadeConcorrenciaTests` (2).
- [x] A última atividade de um evento PUBLICADO não pode ser excluída, pela mesma razão de "publicar exige pelo menos uma atividade" (J3): o evento ficaria na home sem nada em que se inscrever. Em RASCUNHO pode ficar vazio (achado da revisão de 29/11, corrigido por Nayra).
- [x] `messages.properties` com as mensagens `typeMismatch` em português: texto em campo numérico ou de data mostrava a mensagem do Spring em inglês (achado da revisão de 29/11, corrigido por Nayra).
- [x] Testes em `OrganizadorAtividadeTests` (18): lista com inscritos, botão na lista de eventos, criação com `eventoId` forjado ignorado, validação por campo, texto em campo numérico e de data, carga horária acima da duração, RN02 (fim antes ou igual ao início, fora do período, primeiro e último dia), edição, vagas x inscritos, excluir com e sem inscrição, última atividade de evento publicado, evento encerrado, 403 em todas as rotas, PARTICIPANTE barrado e 404.
- **Pronto quando:** trocar o id do evento ou da atividade na URL dá 403, e atividade fora do período do evento é recusada com mensagem. ✔ Verificado nos testes.

### J5. Inscritos e presença — RF08, tela 9 (~2,5h)
- [x] `GET /organizador/atividades/{id}/inscritos` (`OrganizadorPresencaController`, `organizador/atividades/inscritos.html`) com um checkbox `presente` por inscrito, em ordem alfabética. Botão "Inscritos" em cada atividade da tela 8.
- [x] `POST` na mesma URL que salva a presença em lote (`PresencaService.registrar`): os marcados ficam `true`, os desmarcados `false`. Só as inscrições da própria atividade mudam: um id de outra atividade forjado no POST é ignorado.
- [x] Verificar o dono do evento da atividade (RS05), por `AtividadeService.buscarDoOrganizador`: outro organizador dá 403 e id inexistente dá 404.
- [x] Evento ENCERRADO fica congelado: a lista abre só para leitura (checkboxes desabilitados, sem "Salvar") e o POST é recusado com `Não é possível editar um evento encerrado.`. Por isso a presença deve ser marcada antes de encerrar; a confirmação do botão "Encerrar" avisa isso. Combina com a N5, em que "Não" só aparece depois do encerramento. Evento CANCELADO também fica só para leitura.
- [x] A presença só pode ser marcada a partir do início da atividade: antes disso a lista abre só para leitura, com o aviso, e o POST é recusado. Como o participante só cancela antes do início (RN06), o cancelamento nunca apaga uma presença (decisão da revisão de 29/11, feita por Nayra).
- [x] Testes em `PresencaTests` (10).

### J6. Certificado — RF14, RN07, tela 5 (~3h)
- [x] `CertificadoService.gerar(email, eventoId)`: RN07 (evento ENCERRADO e pelo menos uma presença, senão `BusinessException` com as mensagens da seção 9). `eventoId` inexistente dá 404.
- [x] `GET /certificados/{eventoId}` (`CertificadoController`, `certificados/certificado.html`) com nome do participante (da sessão), evento, local, período, atividades com presença, carga horária de cada uma, total de horas, organizador e data de emissão. Erro de regra volta para "Minhas inscrições" com a mensagem.
- [x] Template imprimível com `@media print` (A4 paisagem), que esconde menu, rodapé, mensagens e botões e tem um botão "Imprimir".
- [x] Testes em `CertificadoTests` (8): só atividades com presença e total de horas, impressão, inscrito sem presença, quem nem se inscreveu, evento publicado ou em rascunho, 404, só PARTICIPANTE e link em "Minhas inscrições".

### J7. Seed de eventos e atividades — RT04 (parte) (~1h)
- [x] `SeedEventos` (`config/`, `CommandLineRunner` com `@Order(2)`): 2 eventos do `organizador@eventif.com`, cada um com 3 atividades. Usa as constantes do `SeedUsuarios` (emails e categorias).
- [x] "Semana de Computação" (Semana de Curso): PUBLICADO, de hoje + 7 a hoje + 9 dias, sem inscrições. A oficina "Git e GitHub na prática" tem só 2 vagas, para demonstrar "Vagas esgotadas" (RN05).
- [x] "Congresso de Tecnologia" (Congresso): ENCERRADO, há 20 e 19 dias. O `participante@eventif.com` está inscrito nas três atividades, com presença em duas: o certificado mostra 5 horas, e "Minhas inscrições" mostra Sim, Sim e Não.
- [x] Datas relativas a `LocalDate.now()`, nunca fixas.
- [x] Idempotente: os eventos só são criados enquanto o `organizador@eventif.com` não tem nenhum evento. Antes a checagem era pelo título, e renomear um evento do seed fazia o reinício seguinte criar outro igual (achado da revisão de 29/11, corrigido por Nayra). Se a categoria do seed foi renomeada ou apagada, usa a primeira que existir.
- [x] O seed também roda nos testes. `HomeTests.semEventosMostraAviso` apaga os eventos antes, e `SegurancaTests` passou a usar `/certificados/999999` (o id 1 agora é um evento do seed).
- [x] Testes em `SeedEventosTests` (6): datas relativas e atividades dentro do período, presença do participante, home e inscrição, certificado, idempotência e evento renomeado.

### J8. Extra EX04 — testes JUnit (~2,5h)
- [x] Testes de service com JUnit 5 e Mockito (`@ExtendWith(MockitoExtension.class)`), sem Spring e sem banco: os repositories são mocks. Rodam em cerca de 1 segundo.
  - `EventoServiceTests` (9, `criar` agora usa a trava do usuário e confere o perfil): **RN02** (fim antes do início, evento de um dia, encolher o período com atividade fora), RS05 (outro organizador e id inexistente), publicar sem atividade, publicar, encerrar rascunho e editar encerrado.
  - `AtividadeServiceTests` (14): RN02 da atividade (fim igual ao início, antes e depois do evento, primeiro e último dia), evento encerrado, vagas x inscritos, excluir com e sem inscrições (inclui a trava da J4) última atividade de evento publicado e carga horária (acima da duração, arredondamento, carga menor e horário encurtado).
  - `CertificadoServiceTests` (5): **RN07** (encerrado sem presença, publicado, rascunho, inexistente e certificado com a soma das horas).
  - `InscricaoServiceTests` (12, serviço da Nayra): **RN05** (vaga esgotada e última vaga), RN03, RN04 (duplicada e duplo clique), EX02, RN06, cancelar em evento encerrado, RS06 e perfil conferido no banco.
- [x] Conferido que os testes pegam erro de verdade: com a RN02 do evento ou a RN05 desligadas no service, o teste correspondente falha.
- [x] `mvn test` passando.

### J9. README — RT05 e critério de execução (~1,5h)
- [x] Conteúdo mínimo exigido: nome do projeto e integrantes, pré-requisitos (versões de Java e Docker), passo a passo com `docker compose up` e a URL de acesso, mais os problemas comuns (porta ocupada, permissão no Docker).
- [ ] Link do vídeo (há um TODO no README, para preencher em 03/12).
- [x] Também: variáveis de ambiente (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `APP_PORT`, `DB_PORT`, `TZ`), usuários de teste e senhas com os eventos do seed, roteiro rápido por perfil, estrutura de pacotes, funcionalidades, extras implementados e o que faltou.
- [x] Seção "Sem Docker" com o passo a passo manual completo: criar o banco no PostgreSQL (Linux e Windows), `./mvnw spring-boot:run`, variáveis no bash e no PowerShell, `.jar` e a alternativa com só o banco no Docker.
- [x] Instruções da N3 (credenciais) e da N6 (Docker e variáveis) incorporadas a partir do `docker-compose.yml`, do `docker-compose.dev.yml` e do `application.yml`.
- [ ] Validar tudo em um clone limpo, seguindo **só** o README.

---

## 6. Tarefas conjuntas

### Integração, 30/11
- [ ] Todas as features na `main`, aplicação subindo do zero com o seed.
- [ ] Roteiro de teste de ponta a ponta com os 4 perfis (visitante, participante, organizador, admin).
- [ ] Testes de segurança:
  - [ ] Visitante em `/organizador/**` e `/admin/**` vai para o login.
  - [ ] PARTICIPANTE em `/organizador/**` e `/admin/**` recebe 403.
  - [ ] Organizador A troca o id e tenta alterar evento de B: 403.
  - [ ] Participante A tenta cancelar inscrição de B: negado.
- [ ] Conferir que não há `target/`, `.idea/` nem senha real versionados.

### Vídeo (máximo 10 min), 02/12
Os dois aparecem ou narram.

| Tempo | Conteúdo | Quem |
|---|---|---|
| ~3 min | Fluxos de participante e admin | Nayra |
| ~3 min | Fluxo do organizador | Julia |
| ~1,5 min | Segurança: acesso negado por perfil e 403 trocando o id | as duas |
| ~2,5 min | Código: entidades, `SecurityConfig` e onde estão as regras nos services | cada uma explica a parte que construiu |

### Preparação da arguição, 02/12
O fator F multiplica a nota final, e as perguntas cobrem qualquer parte do código.
- [ ] 1h: cada uma explica à outra o bloco que não escreveu (mapeamentos JPA, `SecurityConfig`, regras de negócio, templates).
- [ ] Cada uma consegue explicar sem consultar: relacionamentos, `UserDetailsService`, `SecurityFilterChain`, ownership do RS05 e RS06, e a paginação do RF09.

### Entrega, 03/12
- [ ] Link do vídeo no README.
- [ ] Tag `final` criada e enviada (`git tag final && git push origin final`).
- [ ] Link do repositório enviado pelo ambiente da disciplina. Se o repositório for privado, dar acesso ao professor.

---

## 7. Cronograma

| Data | Nayra | Julia |
|---|---|---|
| 24–25/11 | Fase 0 | Fase 0 |
| 25–26/11 | N1, N2, N3 (destrava os testes) | J2, começo de J3 |
| 27–28/11 | N4, início de N5 | J3, J4 |
| 29/11 | N5 | J5, J6 |
| 30/11 | Integração | Integração |
| 01/12 | N6 (Docker), N7 | J7, J8, J9 (README e clone limpo) |
| 02/12 | Revisão cruzada, vídeo, preparação da arguição | Revisão cruzada, vídeo, preparação da arguição |
| 03/12 | Tag `final` e envio | Tag `final` e envio |

---

## 8. Mapa de cobertura

Marquem cada linha no final, depois de testar na tela.

| Requisito | Responsável | Requisito | Responsável |
|---|---|---|---|
| RF01, RF02 | Nayra (N2) | RN01 | Nayra (N2) |
| RF03, RF04 | Nayra (N4) | RN02 | Julia (J3, J4) |
| RF05, RF06 | Julia (J3) | RN03–RN06 | Nayra (N5) |
| RF07 | Julia (J4) | RN07 | Julia (J6) |
| RF08 | Julia (J5) | RS01–RS04, RS07 | Nayra (N1) |
| RF09 | Julia (J2) | RS05 | Julia (J3) |
| RF10–RF13 | Nayra (N5) | RS06 | Nayra (N5) |
| RF14 | Julia (J6) | RT01, RT03, RI02, RI03 | as duas |
| RT02 | as duas (derivada e paginada em J2) | RT04 | Nayra (N3) e Julia (J7) |
| RT05 | Julia (J9) com Docker de Nayra (N6) | RI01 | Nayra (Fase 0) |
| EX02 | Nayra (N7) | EX04 | Julia (J8) |

---

## 9. Casos das regras de negócio

Cada linha é um caso a implementar e testar: a situação, o resultado esperado e a mensagem exata que o usuário vê. Usem como:
- **Guia de implementação:** a mensagem entra no `BusinessException` do service.
- **Testes do EX04:** cada linha vira um teste JUnit.
- **Roteiro do vídeo:** os casos de erro são o que mostrar na demonstração.

### Decisões que estes casos assumem (mudem na Fase 0 se quiserem)

1. **Datas:** `Evento.dataInicio` e `dataFim` são `LocalDate` (o evento dura dias). `Atividade.inicio` e `fim` são `LocalDateTime`. "Dentro do período do evento" significa: a data de início da atividade é maior ou igual a `dataInicio` e a data de fim é menor ou igual a `dataFim`.
2. **Cancelar inscrição apaga o registro.** Assim a vaga é liberada e a pessoa pode se inscrever de novo.
3. **Email normalizado** (`trim` e minúsculas) no cadastro e no login.
4. **Inscrição de outro usuário (RS06) dá 403**, igual ao RS05 (`findByIdAndUsuarioEmail(...).orElseThrow(AccessDeniedException)`).
5. **Vagas restantes** = `vagas` − número de inscrições da atividade. Sem lista de espera.
6. **Regras de data do evento (revisão de 29/11).** Cada ação tem a sua janela, e elas não se cruzam:

   | Ação | Quando pode |
   |---|---|
   | Inscrever e cancelar inscrição | Até o início da atividade |
   | Cancelar evento | Até o início da primeira atividade |
   | Marcar presença | A partir do início da atividade |
   | Encerrar evento | A partir do último dia do evento |

   Assim não dá para emitir certificado de algo que não aconteceu, e cancelar (inscrição ou evento) nunca apaga uma presença. Limitação aceita: um evento interrompido no meio não pode ser cancelado (já começou); ele espera o último dia e é encerrado, e quem teve presença recebe o certificado.

### RN01 — Email único (`UsuarioService.cadastrar`) — Nayra

| Situação | Resultado | Mensagem |
|---|---|---|
| Email novo | Conta criada com ROLE_PARTICIPANTE e `ativo = true`; vai para `/login` | `Conta criada com sucesso! Faça login.` |
| Email já cadastrado | Não cria | `Já existe uma conta com este e-mail.` |
| Mesmo email com maiúsculas (`Ana@x.com` e `ana@x.com`) | Tratado como duplicado | `Já existe uma conta com este e-mail.` |
| Duas requisições simultâneas com o mesmo email | Só uma conta é criada; a outra mostra a mensagem acima, sem erro 500 (a coluna `email` tem restrição `unique`) | `Já existe uma conta com este e-mail.` |

### RN02 — Datas de evento e atividade (`EventoService`, `AtividadeService`) — Julia

| Situação | Resultado | Mensagem |
|---|---|---|
| Evento com `dataFim` = `dataInicio` | Aceita | `Evento salvo com sucesso.` |
| Evento com `dataFim` anterior a `dataInicio` | Rejeita | `A data de fim não pode ser anterior à data de início.` |
| Editar o evento e encolher o período, deixando uma atividade fora | Rejeita | `Existem atividades fora do novo período do evento.` |
| Atividade com `fim` igual ou anterior a `inicio` | Rejeita | `O fim da atividade deve ser posterior ao início.` |
| Atividade que começa antes do evento ou termina depois dele | Rejeita | `A atividade deve estar dentro do período do evento (dd/MM/yyyy a dd/MM/yyyy).` |
| Atividade dentro do período, inclusive no primeiro e no último dia | Aceita | `Atividade salva com sucesso.` |

### RN03 — Só se inscreve em evento PUBLICADO (`InscricaoService.inscrever`) — Nayra

| Situação | Resultado | Mensagem |
|---|---|---|
| Atividade de evento PUBLICADO | Segue para as próximas regras | — |
| Atividade de evento em RASCUNHO ou ENCERRADO (POST forjado, ou evento encerrado com a página aberta) | Rejeita e volta para a home (a página desse evento dá 404) | `Este evento não está aberto para inscrições.` |
| `atividadeId` inexistente | Rejeita | `Atividade não encontrada.` |

### RN04 — Sem inscrição duplicada — Nayra

| Situação | Resultado | Mensagem |
|---|---|---|
| Primeira inscrição na atividade | Cria | `Inscrição realizada com sucesso!` |
| Já inscrito na mesma atividade | Rejeita | `Você já está inscrito nesta atividade.` |
| Duplo clique ou duas requisições simultâneas | Só uma inscrição é criada; a outra mostra a mensagem acima, sem erro 500 (restrição única no banco) | `Você já está inscrito nesta atividade.` |
| Cancelou e se inscreve de novo | Permitido (decisão 2) | `Inscrição realizada com sucesso!` |

### RN05 — Vagas (`InscricaoService.inscrever`) — Nayra

| Situação | Resultado | Mensagem |
|---|---|---|
| Vagas restantes maior que 0 | Cria a inscrição; as vagas restantes caem em 1 | `Inscrição realizada com sucesso!` |
| Vagas restantes igual a 0 | Rejeita | `Vagas esgotadas para esta atividade.` |
| Duas pessoas disputam a última vaga ao mesmo tempo | Só uma entra (`PESSIMISTIC_WRITE`); a outra recebe a mensagem de esgotado | `Vagas esgotadas para esta atividade.` |
| Cancelamento de uma inscrição | A vaga volta a ficar disponível | — |

### RN06 — Cancelamento só antes do início (`InscricaoService.cancelar`) — Nayra

| Situação | Resultado | Mensagem |
|---|---|---|
| Agora é anterior ao `inicio` da atividade | Apaga a inscrição | `Inscrição cancelada.` |
| Agora é igual ou posterior ao `inicio` | Rejeita | `Não é possível cancelar: a atividade já começou.` |
| Evento ENCERRADO, mesmo antes do `inicio` (o organizador pode encerrar antes das datas) | Rejeita; o botão também some. A inscrição guarda a presença e o certificado sai dela | `Não é possível cancelar: o evento já foi encerrado.` |
| Inscrição de outro usuário (RS06) | 403, sem mensagem de regra | — |
| Id de inscrição inexistente | 403 (decisão 4) | — |

### RN07 — Certificado (`CertificadoService.gerar`) — Julia

| Situação | Resultado | Mensagem |
|---|---|---|
| Evento ENCERRADO e pelo menos uma presença do usuário | Mostra o certificado só com as atividades com presença e o total de horas (soma de `cargaHoraria`) | — |
| Evento ENCERRADO, mas o usuário não tem presença em nenhuma atividade (inclui quem nem se inscreveu) | Rejeita | `Você não tem presença registrada neste evento.` |
| Evento PUBLICADO ou RASCUNHO | Rejeita | `O certificado só fica disponível após o encerramento do evento.` |
| `eventoId` inexistente | 404 | — |

### Regras auxiliares (não numeradas no PDF, mas evitam erro 500 na demonstração)

| Situação | Responsável | Mensagem |
|---|---|---|
| Publicar evento que não está em RASCUNHO | Julia | `Só é possível publicar um evento em rascunho.` |
| Encerrar evento que não está PUBLICADO | Julia | `Só é possível encerrar um evento publicado.` |
| Encerrar antes do último dia do evento | Julia | `O evento só pode ser encerrado a partir do último dia (dd/MM/yyyy).` |
| Cancelar evento que não está PUBLICADO | Julia | `Só é possível cancelar um evento publicado.` |
| Cancelar evento cuja primeira atividade já começou | Julia | `Não é possível cancelar: o evento já começou. Encerre-o a partir do último dia.` |
| Editar evento CANCELADO (ou criar, editar, excluir atividade dele) | Julia | `Não é possível editar um evento cancelado.` |
| Marcar presença antes do início da atividade | Julia | `A presença só pode ser registrada a partir do início da atividade (dd/MM/yyyy HH:mm).` |
| Cancelar inscrição de evento cancelado | Nayra | `Esta inscrição não pode ser cancelada: o evento foi cancelado.` |
| Criar evento depois de ter o perfil de organizador retirado (sessão antiga) | Nayra | `Só organizadores podem criar eventos. Se o seu perfil mudou, saia e entre de novo.` |
| Excluir evento que não está em RASCUNHO | Julia | `Só é possível excluir eventos em rascunho.` |
| Editar evento ENCERRADO | Julia | `Não é possível editar um evento encerrado.` |
| Publicar evento sem nenhuma atividade | Julia | `Cadastre pelo menos uma atividade antes de publicar o evento.` |
| Reduzir `vagas` abaixo do número de inscritos | Julia | `As vagas não podem ser menores que o número de inscritos (N).` |
| Carga horária maior que a duração da atividade (arredondada para cima) | Julia | `A carga horária não pode passar da duração da atividade (1h30).` |
| Excluir atividade que tem inscrições | Julia | `Não é possível excluir uma atividade com inscrições.` |
| Excluir a última atividade de um evento PUBLICADO | Julia | `Um evento publicado precisa ter pelo menos uma atividade. Cadastre outra antes de excluir esta.` |
| Excluir categoria que tem eventos | Nayra | `Não é possível excluir uma categoria que possui eventos.` |
| Retirar ou conceder perfil a um ADMIN | Nayra | `O perfil de um administrador não pode ser alterado.` |
| Criar ou renomear categoria com nome que já existe (sem diferenciar maiúsculas) | Nayra | `Já existe uma categoria com este nome.` |
| Conceder ORGANIZADOR a quem já é organizador | Nayra | `Este usuário já é organizador.` |
| Retirar ORGANIZADOR de quem não é organizador | Nayra | `Este usuário não é organizador.` |
| Retirar ORGANIZADOR de quem tem eventos | Nayra | `Não é possível retirar o perfil de um organizador que possui eventos.` |
| Conceder ORGANIZADOR a quem tem inscrições | Nayra | `Não é possível tornar organizador um participante que tem inscrições: ele perderia o acesso a elas e aos certificados.` |
| Inscrever quem foi promovido a organizador com a sessão antiga aberta | Nayra | `Só participantes podem se inscrever. Se o seu perfil mudou, saia e entre de novo.` |
| Inscrever em atividade que já começou | Nayra | `Esta atividade já começou; as inscrições estão encerradas.` |
| EX02: inscrever em atividade com horário que cruza com outra inscrição da pessoa (só contam eventos PUBLICADOS) | Nayra | `Você já está inscrito em "<atividade>" (<data e horário>), que tem horário em conflito com esta atividade.` |

### Validação por campo (RT03) — as duas

Estas mensagens aparecem com `th:errors` ao lado do campo. Não chegam ao service.

| Anotação | Mensagem |
|---|---|
| `@NotBlank` / `@NotNull` | `Campo obrigatório.` |
| `@Email` | `E-mail inválido.` |
| Mínimo de 6 na senha (`@Pattern`, para não somar com o `@NotBlank` na senha vazia) | `A senha deve ter pelo menos 6 caracteres.` |
| `@Positive` em `vagas` e `cargaHoraria` | `Deve ser maior que zero.` |

### Testes JUnit do EX04 (sugestão de Julia, J8)

Três testes bastam para o extra. Estes são os mais baratos e cobrem serviços diferentes:
- **RN02:** evento com `dataFim` anterior a `dataInicio` lança `BusinessException`.
- **RN05:** atividade com 0 vagas restantes lança `BusinessException` na inscrição.
- **RN07:** evento ENCERRADO sem presença lança `BusinessException` ao gerar o certificado.

Se sobrar tempo, acrescentem RN04 e RN06.
