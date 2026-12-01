# EventIF — Sistema de Gestão de Eventos Acadêmicos

Aplicação web para criar eventos acadêmicos (semanas de curso, congressos) com atividades, inscrições de participantes, registro de presença e certificado.

Feita com Spring Boot 3.5, Thymeleaf, Spring Security, Spring Data JPA e PostgreSQL.

## Integrantes

- Nayra de Sousa
- Julia Abreu

## Vídeo de apresentação

<!-- TODO antes da entrega (03/12): colar o link do vídeo (até 10 min). -->
Link: https://www.youtube.com/watch?v=7HcRu-kk6Vw

## Pré-requisitos

| Para rodar | Precisa de |
|---|---|
| Com Docker (recomendado) | **Docker** 20.10 ou mais novo, com o **Docker Compose v2** (comando `docker compose`, com espaço) e **Git** |
| Sem Docker | **Java 21** (JDK 21 ou mais novo), **PostgreSQL** 14 ou mais novo (testado com o 16) e **Git** |
| Só os testes | **Java 21** (os testes usam H2 em memória e não precisam de PostgreSQL nem de Docker) |

O Maven **não** precisa estar instalado: o projeto traz o Maven Wrapper (`./mvnw`), que baixa a versão certa na primeira execução. Isso exige internet.

## Como executar (com Docker)

```bash
git clone https://github.com/NayraSousa/EventIF.git
cd EventIF
docker compose up --build
```

1. A primeira subida leva cerca de 1 minuto, porque baixa as imagens e compila o projeto. As próximas são bem mais rápidas.
2. Espere aparecer `Started EventIfApplication` no log.
3. Abra **http://localhost:8080** e entre com um dos [usuários de teste](#usuários-de-teste).

O compose sobe dois containers:
- `eventif-db`: PostgreSQL 16;
- `eventif-app`: a aplicação, que só sobe depois que o banco responde ao healthcheck.

Os usuários, as categorias e os eventos de exemplo são criados na primeira subida.

| Para | Comando |
|---|---|
| Parar (os dados ficam guardados) | `Ctrl+C` e depois `docker compose down` |
| Rodar em segundo plano | `docker compose up --build -d` (log: `docker compose logs -f app`) |
| Apagar também os dados do banco | `docker compose down -v` (na próxima subida, o seed recria tudo) |
| Usar outra porta, se a 8080 estiver ocupada | `APP_PORT=8081 docker compose up --build` e abrir http://localhost:8081 |

**Problemas comuns**
- **`port is already allocated` na 8080:** outra aplicação usa a porta. Use o `APP_PORT` da tabela acima.
- **`permission denied ... docker.sock`:** o seu usuário não tem permissão no Docker. Rode os comandos com `sudo` ou coloque o usuário no grupo `docker`.
- **Um PostgreSQL já instalado na máquina não atrapalha:** o banco do compose não publica a porta 5432 no computador, e a aplicação fala com ele pela rede interna do Docker.

## Como executar (sem Docker)

### 1. Criar o banco no PostgreSQL

Com o PostgreSQL instalado e rodando, crie o usuário e o banco `eventif` (senha `eventif`).

Linux:

```bash
sudo -u postgres psql -c "CREATE USER eventif WITH PASSWORD 'eventif';"
sudo -u postgres psql -c "CREATE DATABASE eventif OWNER eventif;"
```

Windows ou macOS: abra o `psql` como o usuário `postgres` (ou use o pgAdmin) e rode:

```sql
CREATE USER eventif WITH PASSWORD 'eventif';
CREATE DATABASE eventif OWNER eventif;
```

As tabelas **não** precisam ser criadas à mão: o Hibernate cria e ajusta as tabelas na subida (`ddl-auto: update`).

### 2. Rodar a aplicação

```bash
git clone https://github.com/NayraSousa/EventIF.git
cd EventIF
./mvnw spring-boot:run          # no Windows: mvnw.cmd spring-boot:run
```

Abra **http://localhost:8080**.

O banco esperado é `localhost:5432` (banco, usuário e senha `eventif`). Para usar outro banco, porta, usuário ou senha, defina as [variáveis de ambiente](#variáveis-de-ambiente) antes do comando:

```bash
DB_URL=jdbc:postgresql://localhost:5433/eventif DB_USER=meuusuario DB_PASSWORD=minhasenha ./mvnw spring-boot:run
```

No Windows (PowerShell):

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5433/eventif"; $env:DB_USER="meuusuario"; $env:DB_PASSWORD="minhasenha"; .\mvnw.cmd spring-boot:run
```

Para gerar o `.jar` e rodar sem o Maven:

```bash
./mvnw package -DskipTests
java -jar target/eventif-0.0.1-SNAPSHOT.jar
```

### Alternativa: só o banco no Docker

Se tiver Docker mas quiser rodar a aplicação pelo `./mvnw` (como no desenvolvimento), o `docker-compose.dev.yml` publica a porta do banco em `localhost:5432`:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d db
./mvnw spring-boot:run
```

Com a 5432 ocupada, use `DB_PORT=5433` no primeiro comando e `DB_URL=jdbc:postgresql://localhost:5433/eventif` no segundo.

### Banco criado antes do status CANCELADO

Só para quem já tinha o banco antes desta versão. O Hibernate cria uma restrição com os status aceitos e não a atualiza depois. Recrie a restrição (os dados ficam):

```bash
docker exec eventif-db psql -U eventif -c "ALTER TABLE evento DROP CONSTRAINT evento_status_check, ADD CONSTRAINT evento_status_check CHECK (status IN ('RASCUNHO','PUBLICADO','ENCERRADO','CANCELADO'));"
```

Ou apague o banco e deixe o seed recriar tudo: `docker compose down -v`.

## Testes

```bash
./mvnw test
```

São **214 testes**, todos rodando com **H2 em memória**, sem PostgreSQL nem Docker. Eles são de dois tipos:
- **Integração:** sobem a aplicação e passam pelo controller, pela segurança, pelo template e pelo banco.
- **Unidade:** testam só os services, com JUnit e Mockito (extra EX04).

## Variáveis de ambiente

Todas são opcionais. Sem elas, valem os padrões abaixo, que funcionam com o banco do Docker e com o passo a passo "Sem Docker".

| Variável | Padrão | Para que serve |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/eventif` | URL JDBC do PostgreSQL. No `docker-compose.yml` já vem como `jdbc:postgresql://db:5432/eventif`. |
| `DB_USER` | `eventif` | Usuário do banco |
| `DB_PASSWORD` | `eventif` | Senha do banco (de desenvolvimento, não é segredo real) |
| `APP_PORT` | `8080` | Só no `docker compose`: porta do computador em que a aplicação fica acessível |
| `DB_PORT` | `5432` | Só com o `docker-compose.dev.yml`: porta do computador em que o banco fica acessível |
| `TZ` | `America/Sao_Paulo` (nos containers) | Fuso horário. Os containers vêm em UTC, e sem isso as regras de "a atividade já começou" errariam por 3 horas. Sem Docker, vale o fuso do computador. |

## Usuários de teste

Criados automaticamente na primeira subida. São só para desenvolvimento e demonstração.

| Perfil | Email | Senha | O que já tem pronto |
|---|---|---|---|
| ADMIN | `admin@eventif.com` | `admin123` | Categorias "Semana de Curso" e "Congresso" |
| ORGANIZADOR | `organizador@eventif.com` | `org123` | Dois eventos, cada um com 3 atividades |
| PARTICIPANTE | `participante@eventif.com` | `part123` | Inscrições e presença no evento encerrado |

Os eventos do seed têm datas relativas ao dia em que a aplicação sobe pela primeira vez:

| Evento | Situação | Para demonstrar |
|---|---|---|
| **Semana de Computação** | PUBLICADO, daqui a 7 a 9 dias, sem inscrições | Inscrição, cancelamento e vagas. A oficina "Git e GitHub na prática" tem só 2 vagas, para mostrar "Vagas esgotadas". |
| **Congresso de Tecnologia** | ENCERRADO, há 20 dias | O participante tem presença em 2 das 3 atividades. O certificado mostra as duas e 5 horas no total. |

Para criar outro participante, use "Criar conta" na tela de login. Para ter outro organizador, o admin o promove em "Usuários" (vale a partir do próximo login da pessoa). Só dá para promover quem ainda não tem inscrições, então o `participante@eventif.com` do seed não pode ser promovido: crie uma conta nova para isso.

### Roteiro rápido

1. **Visitante:** a home lista os eventos publicados, com filtro por categoria. Clique na "Semana de Computação" para ver as atividades.
2. **Participante:** inscreva-se numa atividade da "Semana de Computação". Em "Minhas inscrições", cancele a inscrição ou abra o certificado do "Congresso de Tecnologia".
3. **Organizador:** em "Meus eventos", crie um evento, cadastre atividades, publique e, em "Inscritos", marque as presenças antes de encerrar. A presença só é liberada a partir do início de cada atividade, e "Encerrar" só aparece a partir do último dia do evento. Para demonstrar o ciclo inteiro no mesmo dia, crie um evento de hoje com uma atividade que comece dali a uns 5 minutos, publique, inscreva o participante, espere o horário de início, marque a presença e encerre. Antes do início, o botão é "Cancelar evento".
4. **Admin:** gerencie as categorias e promova ou rebaixe organizadores em "Usuários".

## Estrutura de pacotes

Pacote raiz `br.edu.ifce.eventif`, em camadas: controller → service → repository. As regras de negócio ficam nos services.

```
src/main/java/br/edu/ifce/eventif/
├── config/       SecurityConfig (rotas por perfil, login, BCrypt) e os seeds SeedUsuarios e SeedEventos
├── controller/   Recebem as requisições, chamam o service e escolhem o template. Sem regra de negócio.
├── dto/          Formulários com Bean Validation (EventoForm, AtividadeForm, CadastroForm, CategoriaForm)
│                 e objetos de tela (Certificado, DetalheEvento, MinhaInscricao...)
├── exception/    BusinessException (erro de regra, vira mensagem na tela) e
│                 RecursoNaoEncontradoException (404)
├── model/        Entidades JPA: Usuario, Perfil, Categoria, Evento, Atividade, Inscricao,
│                 e os enums StatusEvento e TipoAtividade
├── repository/   Interfaces Spring Data JPA, incluindo as travas PESSIMISTIC_WRITE de vagas e horários
└── service/      Regras de negócio (RN01 a RN07), dono do registro (RS05, RS06) e UsuarioDetailsService

src/main/resources/
├── application.yml   Conexão com o banco (variáveis DB_*) e JPA
└── templates/        Thymeleaf: fragments/layout.html (menu, mensagens, rodapé), home, eventos,
                      inscrições, certificado, organizador/, admin/ e páginas de erro (403, 404)

src/test/java/br/edu/ifce/eventif/
├── config/       Seeds e matriz de acesso por perfil (SegurancaTests)
├── controller/   Testes de integração de cada tela
└── service/      Testes de unidade com Mockito (EX04) e testes de concorrência
```

## Funcionalidades

| Perfil | O que pode fazer |
|---|---|
| **Visitante** | Ver a home com os eventos publicados (paginada e com filtro por categoria) e os detalhes de cada evento. Criar conta e entrar. |
| **Participante** | Inscrever-se em atividades, cancelar antes do início, ver "Minhas inscrições" com a presença, e abrir e imprimir o certificado de eventos encerrados. |
| **Organizador** | Criar, editar, publicar, encerrar, cancelar e excluir os próprios eventos. Cadastrar atividades, ver os inscritos e marcar a presença. |
| **Admin** | Cadastrar, editar e excluir categorias. Promover participantes a organizador e retirar o perfil. |

**Regras principais**
- **RN01:** email único. Maiúsculas não contam como diferença.
- **RN02:** datas coerentes. O fim não vem antes do início, e as atividades ficam dentro do período do evento.
- **RN03:** só se inscreve em evento publicado.
- **RN04:** não há inscrição duplicada, nem com duplo clique.
- **RN05:** respeita as vagas. Com duas pessoas na última vaga, só uma entra.
- **RN06:** cancelar só antes do início da atividade.
- **RN07:** o certificado só sai com o evento encerrado e pelo menos uma presença.
- **Carga horária:** não pode passar da duração da atividade, arredondada para cima, para o certificado não mostrar mais horas do que a atividade durou. Pode ser menor, para descontar intervalos.
- **Datas do evento:**

  | Ação | Quando pode |
  |---|---|
  | Inscrever e cancelar inscrição | Até o início da atividade |
  | Cancelar evento | Até o início da primeira atividade |
  | Marcar presença | A partir do início da atividade |
  | Encerrar evento | A partir do último dia do evento |

  Evento cancelado sai da home, não aceita mudanças e não gera certificado. As inscrições ficam em "Minhas inscrições" como "Evento cancelado".

**Segurança**
- **RS01–RS04 e RS07:**
  - senha com BCrypt;
  - login próprio;
  - rotas por perfil;
  - menu que mostra só o que o perfil pode acessar.
- **RS05 e RS06:**
  - um organizador que troca o id na URL para o evento de outro recebe 403;
  - o mesmo vale para a inscrição de outro participante.

## Extras implementados

- **EX02 — sem horários sobrepostos:**
  - O participante não consegue se inscrever em duas atividades com horários que se cruzam, mesmo em eventos diferentes.
  - A página do evento avisa o conflito e esconde o botão "Inscrever-se".
  - Uma trava no banco impede que duas abas abertas ao mesmo tempo passem pela regra.
- **EX04 — testes JUnit:**
  - Testes de unidade dos services com JUnit 5 e Mockito, sem Spring e sem banco. Cobrem RN02, RN03, RN04, RN05, RN06, RN07, RS05, RS06 e EX02.
  - Além deles, há testes de integração de todas as telas e testes de concorrência com threads de verdade.

## O que faltou

Limitações conhecidas:
- **Certificado em PDF:** o certificado é uma página pronta para impressão. Para ter o arquivo, use "Imprimir" e escolha "Salvar como PDF" no navegador. A aplicação não gera o PDF sozinha.
- **Troca de perfil:** promover ou rebaixar um usuário só vale no próximo login dele, porque o perfil fica guardado na sessão. Cada usuário tem um perfil só, por isso quem já tem inscrições não pode ser promovido (perderia o acesso a elas e aos certificados).
- **Horários alterados depois das inscrições:** se o organizador mudar o horário de uma atividade que já tem inscritos, pode surgir conflito entre inscrições que já existiam. O EX02 vale no momento da inscrição.
- **Evento interrompido no meio:** depois que a primeira atividade começa, o evento não pode mais ser cancelado. Ele espera o último dia para ser encerrado, e até lá continua aceitando inscrições nas atividades seguintes (o organizador pode excluir as que não têm inscritos).
- **Banco sem migrations:** as tabelas são criadas e ajustadas pelo Hibernate (`ddl-auto: update`), sem Flyway ou Liquibase. O `update` não altera restrições que já existem: um banco criado antes do status CANCELADO recusa o cancelamento até a restrição ser recriada (veja [Banco criado antes do status CANCELADO](#banco-criado-antes-do-status-cancelado)). Um banco novo já nasce certo.
- **Extras:** os outros extras do enunciado, além de EX02 e EX04, não foram implementados.
