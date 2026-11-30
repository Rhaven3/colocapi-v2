# syntax=docker/dockerfile:1

# Le build Maven tourne sur l'architecture de la machine de build ($BUILDPLATFORM) : le jar est le même pour
# toutes les architectures, seule l'image d'exécution est déclinée (amd64, arm64). Évite d'émuler Maven en arm64.
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk AS build

WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/colocapi.jar extract --layers --launcher --destination target/extracted

FROM eclipse-temurin:25-jre-alpine AS runtime

# COLOC_LEGACY_IMPORT_DIR : si l'ancien volume de données JSON est monté sur /app/data, il est importé
# dans PostgreSQL au premier démarrage (base vide). Sans volume monté, la base reste vide
# (COLOC_SEED_EMPTY_DATABASE=true pour y mettre les données de départ).
ENV HOST=0.0.0.0 \
    PORT=3000 \
    COLOC_LEGACY_IMPORT_DIR=/app/data \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# UID 1000 = même UID que l'utilisateur "node" de l'ancien backend : l'ancien volume reste lisible
RUN addgroup -S -g 1000 app && adduser -S -u 1000 -G app app

WORKDIR /app

COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./

USER app

EXPOSE 3000

# /actuator/health vérifie aussi la connexion à PostgreSQL
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -qO- "http://127.0.0.1:${PORT}/actuator/health" >/dev/null || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
