# syntax=docker/dockerfile:1

# --- build stage: dependencies cached separately from sources -----------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

COPY .mvn/ .mvn/
# Git on Windows drops the exec bit; force it so a fresh clone builds everywhere.
COPY --chmod=0755 mvnw .
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package

# --- runtime stage: JRE only, non-root, no build tools ------------------------
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S app && adduser -S app -G app
WORKDIR /app

COPY --from=build /build/target/*.jar app.jar
RUN chown -R app:app /app

USER app
EXPOSE 8080

# BusyBox wget ships with Alpine, so the check needs no extra package.
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
