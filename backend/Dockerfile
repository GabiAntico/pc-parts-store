# The store's API (D-002). Build context: backend/.

FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
# The dependencies first, so they stay cached while only the code changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
COPY src/ src/
# The tests run in CI and in scripts/check-in-docker.sh, not here.
RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home store
WORKDIR /app
COPY --from=build /src/target/pc-parts-store.jar app.jar
USER store
EXPOSE 8080
# The JVM sizes its heap from the container's memory limit, not the host's.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
