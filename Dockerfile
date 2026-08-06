# ================================================================
# Dockerfile — Portail Communautaire API
# Spring Boot 4.0.5 | Java 21 | Multi-stage build
# Image finale ~130 MB | Optimisé pour VPS 2 GB RAM
# ================================================================

# ── Étape 1 : Build Maven ─────────────────────────────────────
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build

WORKDIR /workspace

# Copier pom.xml séparément → cache Maven des dépendances
# Si seul le code change, Maven ne re-télécharge pas les deps
COPY pom.xml .
RUN mvn dependency:go-offline -B -q

# Copier le code source
COPY src ./src

# Build en profil prod — skip tests (les ITs nécessitent PostgreSQL)
RUN mvn package -DskipTests -B -q -Pprod

# Extraire les couches du JAR Spring Boot Layered
RUN java -Djarmode=layertools \
    -jar target/portail-communautaire-api-*.jar \
    extract --destination /layers

# ── Étape 2 : Image d'exécution minimale ──────────────────────
FROM eclipse-temurin:21-jre-alpine

# Timezone Afrique/Kinshasa (UTC+2)
RUN apk add --no-cache tzdata && \
    cp /usr/share/zoneinfo/Africa/Kinshasa /etc/localtime && \
    echo "Africa/Kinshasa" > /etc/timezone && \
    apk del tzdata

# Utilisateur non-root pour la sécurité
RUN addgroup -S portail && adduser -S portail -G portail
USER portail

WORKDIR /app

# Copier les couches du JAR (ordre = du moins au plus changeant)
# → Optimise le cache Docker : seule la couche 'application' change
COPY --from=build /layers/dependencies/          ./
COPY --from=build /layers/spring-boot-loader/   ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/          ./

# Port exposé
EXPOSE 8080

# Options JVM adaptées à un VPS 2 GB RAM
# -Xms128m  : Heap initial (économie au démarrage)
# -Xmx384m  : Heap max (laisse de la RAM au système)
# -XX:+UseZGC : ZGC — faible latence, disponible Java 21
# -XX:+UseContainerSupport : Détecte les limites mémoire Docker
ENV JAVA_OPTS="-Xms128m -Xmx384m \
    -XX:+UseContainerSupport \
    -XX:MaxRAMPercentage=40.0 \
    -XX:+UseZGC \
    -XX:+ZGenerational \
    -Djava.security.egd=file:/dev/./urandom \
    -Dspring.profiles.active=prod"

ENTRYPOINT ["sh", "-c", \
    "java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
