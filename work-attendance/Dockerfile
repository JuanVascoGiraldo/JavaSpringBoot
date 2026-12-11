# Two ways to build the image:
#   docker build .                    -> compiles the jar inside Docker (local use, docker compose)
#   docker build --target prebuilt .  -> uses the jar already built in target/ (CI pipeline, which
#                                        has the Maven dependencies cached and has already run the tests)

# Compile the jar (only used by the default target)
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Lightweight runtime with only the JRE and a non-root user
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
EXPOSE 8000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

# CI: copy the jar built by the pipeline (run "mvnw package" first)
FROM runtime AS prebuilt
COPY target/work-attendance-*.jar app.jar
USER app

# Default: copy the jar compiled in the build stage
FROM runtime AS app
COPY --from=build /app/target/work-attendance-*.jar app.jar
USER app
