FROM eclipse-temurin:21-jdk AS build

WORKDIR /workspace

COPY gradlew gradlew.bat settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew

COPY src ./src
RUN set -eu; \
    attempt=1; \
    until ./gradlew clean test bootJar --no-daemon; do \
      if [ "$attempt" -ge 3 ]; then \
        exit 1; \
      fi; \
      wait_seconds=$((attempt * 10)); \
      echo "Gradle build failed; retrying in ${wait_seconds}s"; \
      sleep "$wait_seconds"; \
      attempt=$((attempt + 1)); \
    done

FROM eclipse-temurin:21-jre AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/build/libs/naisa-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

HEALTHCHECK --interval=5s --timeout=5s --retries=20 \
  CMD curl --fail --silent http://localhost:8080/v3/api-docs || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
