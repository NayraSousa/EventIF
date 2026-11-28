# Imagem da aplicação EventIF (tarefa N6). Multi-stage: o primeiro estágio compila com o JDK e o
# Maven Wrapper; o segundo só roda o .jar com o JRE, então a imagem final não leva código-fonte,
# Maven nem o JDK inteiro.
#
# Uso normal: docker compose up --build   (ver docker-compose.yml e README)

# ---------- 1. Build ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Primeiro só o que define as dependências. Enquanto o pom.xml não muda, o Docker reaproveita esta
# camada e não baixa tudo de novo quando só o código mudou.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

# Depois o código. Os testes ficam de fora do build da imagem (rodam com ./mvnw test, usando H2).
COPY src/ src/
RUN ./mvnw -B -q package -DskipTests

# ---------- 2. Execução ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Roda sem root: se alguém explorar a aplicação, não ganha root no container.
RUN groupadd --system eventif && useradd --system --gid eventif --no-create-home eventif

COPY --from=build /app/target/eventif-*.jar app.jar
USER eventif

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
