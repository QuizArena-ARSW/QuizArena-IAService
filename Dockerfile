# ==========================================================
# Dockerfile del Servicio de IA (mismo patron multi-etapa que
# Identidad/Juego/Gateway: compila con Maven, corre solo el .jar).
# ==========================================================

# ---------- Etapa 1: compilar ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# ---------- Etapa 2: ejecutar ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S quizarena && adduser -S quizarena -G quizarena
USER quizarena

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8083
ENV JAVA_OPTS=""

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
