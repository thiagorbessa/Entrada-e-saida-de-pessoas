FROM maven:3.9-eclipse-temurin-22 AS build
WORKDIR /workspace
COPY . .
ARG SERVICE_MODULE
ARG SKIP_TESTS=true
RUN if [ "${SERVICE_MODULE}" = "all" ]; then \
      mvn -B -DskipTests=${SKIP_TESTS} test; \
    else \
      mvn -B -DskipTests=${SKIP_TESTS} -pl ${SERVICE_MODULE} -am package; \
    fi

FROM eclipse-temurin:22-jre
WORKDIR /app
ARG SERVICE_MODULE
ARG SERVICE_ARTIFACT
COPY --from=build /workspace/${SERVICE_MODULE}/target/${SERVICE_ARTIFACT}-2.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]