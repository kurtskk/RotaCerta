# Estágio 1: compila o projeto com Maven dentro do container
FROM maven:3.9.6-eclipse-temurin-21 AS builder

WORKDIR /build

# Copia os arquivos de configuração do Maven primeiro (cache de dependências)
COPY pom.xml .

# Baixa dependências (camada em cache se o pom.xml não mudar)
RUN mvn dependency:go-offline -DskipTests -q

# Copia o código fonte e compila
COPY src ./src
RUN mvn package -DskipTests -q

# Estágio 2: imagem final com apenas o JRE para rodar a aplicação
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Copia o JAR compilado do estágio anterior
COPY --from=builder /build/target/rotacerta-integracao-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
