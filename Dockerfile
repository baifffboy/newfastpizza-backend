# Универсальный Dockerfile для всех сервисов: docker build --build-arg MODULE=auth-service .
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl bom,${MODULE} -am -DskipTests package

FROM eclipse-temurin:21-jre
ARG MODULE
WORKDIR /app
RUN useradd --system --no-create-home appuser
COPY --from=build /workspace/${MODULE}/target/${MODULE}-*-SNAPSHOT.jar app.jar
USER appuser
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
