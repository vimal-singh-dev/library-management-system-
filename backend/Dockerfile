# Stage 1: Build
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Minimal non-root runtime
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S libraryos && adduser -S libraryos -G libraryos
WORKDIR /app
COPY --from=builder /app/target/libraryos-backend-*.jar /app/app.jar
RUN chown -R libraryos:libraryos /app
USER libraryos

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
