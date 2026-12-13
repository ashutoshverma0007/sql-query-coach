# =============================================================================
# Stage 1: Maven build stage
# =============================================================================
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /app

# Download dependencies first so Docker caches this layer unless pom.xml changes
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Copy application source and package the executable Spring Boot JAR
COPY src ./src
RUN mvn -B clean package -DskipTests

# =============================================================================
# Stage 2: Slim JRE runtime stage (non-root user)
# =============================================================================
FROM eclipse-temurin:17-jre-jammy AS runtime

RUN groupadd --system appgroup && useradd --system --gid appgroup --uid 1001 appuser
WORKDIR /app

COPY --from=builder --chown=appuser:appgroup /app/target/sql-query-coach-*.jar /app/app.jar

USER appuser

# Render and Railway inject PORT at runtime; default to 8080 for local Docker runs
ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT} -jar /app/app.jar"]
