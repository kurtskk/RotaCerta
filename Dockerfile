FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY target/rotacerta-integracao-1.0.0.jar app.jar

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
