# Build multi-stage do backend Spring Boot (Java 17 / Maven).
FROM maven:3.9.5-eclipse-temurin-17 AS build
WORKDIR /app

# Cache de dependências: copia só o pom primeiro.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# Runtime enxuto (apenas JRE).
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
