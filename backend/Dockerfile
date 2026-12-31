# Build stage: compile with the Maven wrapper (no global Maven needed).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Resolve dependencies first so this layer is cached until pom.xml changes.
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

# Runtime stage: only a JRE and the jar, running as an unprivileged user.
FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home salaq
WORKDIR /app
COPY --from=build /build/target/booking-*.jar app.jar
USER salaq
EXPOSE 8080
# Small default heap so it fits free hosting tiers (512 MB); override with JAVA_TOOL_OPTIONS.
ENV JAVA_TOOL_OPTIONS="-Xmx320m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
