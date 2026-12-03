# syntax=docker/dockerfile:1

# Production image for the Spring Boot backend.
# Build from the backend folder:
#   docker build -t uce-backend backend

# ---- Build stage ----
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Download dependencies first to reuse the layer cache when only source code changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests run in CI; the image build only packages the application.
RUN ./mvnw -B -q package -DskipTests && cp target/*.jar app.jar

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Run as a non-root user.
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build --chown=spring:spring /workspace/app.jar app.jar
USER spring

# No secrets here: database, Keycloak and other settings are injected at runtime.
ENV SPRING_PROFILES_ACTIVE=prod \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

EXPOSE 8080

# The health check is defined in the deployment compose file (DP-290),
# once the /health endpoint from DP-172 is merged.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
