# ---------- ETAPA 1: compilar o projeto ----------
# Imagem com Maven + JDK 21 (só existe durante o build, não vai pra imagem final)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copia só o pom.xml primeiro: o Docker guarda em cache as dependências baixadas
# e só baixa de novo se o pom.xml mudar (builds seguintes ficam bem mais rápidos)
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Agora copia o código e gera o .jar (sem rodar testes: eles precisam de banco)
COPY src ./src
RUN mvn -B package -DskipTests

# ---------- ETAPA 2: imagem final, só com o necessário pra rodar ----------
# JRE (sem Maven, sem compilador) = imagem bem menor
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

# ---------- Tracing: dd-java-agent (Datadog APM) ----------
# ADD com URL: o Docker BAIXA o arquivo durante o build (segue redirecionamentos),
# então não precisamos de curl/wget dentro da imagem. Esta URL oficial da Datadog
# sempre entrega a ÚLTIMA versão do tracer Java.
# Trade-off: "latest" = build não reproduzível (hoje e daqui a 6 meses podem baixar
# versões diferentes). Em produção, fixe uma versão (ex.: pelo Maven Central).
ADD https://dtdg.co/latest-java-tracer /app/dd-java-agent.jar

# -javaagent:<jar> faz a JVM carregar o tracer ANTES do main(). Ele instrumenta
# (reescreve em memória) JDBC, Spring etc. para medir o tempo de cada chamada.
# A flag precisa vir ANTES de "-jar app.jar": o que vem depois do -jar é argumento
# da aplicação, não da JVM.
ENTRYPOINT ["java", "-javaagent:/app/dd-java-agent.jar", "-jar", "app.jar"]
