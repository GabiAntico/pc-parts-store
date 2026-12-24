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
# The application and its libraries as separate jars, which start quicker than one jar of jars and can be cached.
RUN java -Djarmode=tools -jar target/pc-parts-store.jar extract --destination /app

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home store
WORKDIR /app
COPY --from=build /app/ ./
# One start with no database, which ends once everything is wired. It leaves the classes loaded and linked in
# app.aot, and the store starts from there: 54 seconds instead of 95 on a tenth of a CPU (D-027). It has to run on this
# very JVM and collector. The heap is set, so the machine that builds the image makes no difference.
RUN java -XX:+UseSerialGC -Xms64m -Xmx256m -XX:AOTCacheOutput=app.aot \
        -Dspring.context.exit=onRefresh \
        -Dspring.datasource.url=jdbc:postgresql://none/none \
        -Dspring.flyway.enabled=false \
        -Dspring.jpa.hibernate.ddl-auto=none \
        -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
        -Dspring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect \
        -jar pc-parts-store.jar \
    && test -s app.aot
USER store
EXPOSE 8080
# The JVM sizes its heap from the container's memory limit, not the host's. The serial collector is the one for small
# containers, and the cache was made with it; the first 64 MB are where the cache's objects go.
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-Xms64m", "-XX:MaxRAMPercentage=75", "-XX:AOTCache=app.aot", "-jar", "pc-parts-store.jar"]
