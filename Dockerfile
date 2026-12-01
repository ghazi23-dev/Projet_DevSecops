# =====================================================================
# Dockerfile MULTI-STAGE
#   Etape 1 "build"   : image lourde avec Maven + JDK -> compile le JAR
#   Etape 2 "runtime" : image legere avec seulement le JRE -> execute le JAR
# Resultat : l'image finale ne contient ni Maven, ni le code source,
# ni le JDK -> plus petite et moins de vulnerabilites (surface d'attaque reduite)
# =====================================================================

# ---------- ETAPE 1 : BUILD ----------
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app

# On copie d'abord UNIQUEMENT le pom.xml et on telecharge les dependances.
# Docker met cette couche en cache : tant que le pom.xml ne change pas,
# les dependances ne sont pas retelechargees a chaque build.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Puis le code source, et on construit le JAR.
# -DskipTests : les tests ont DEJA ete executes par le pipeline CI (job Build & Tests).
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- ETAPE 2 : RUNTIME ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Securite 1 : appliquer les correctifs de securite du systeme Alpine.
# L'image officielle peut avoir du retard sur les correctifs (ex : CVE-2026-124709 OpenSSL
# detectee par Trivy). --no-cache : pas de cache apk laisse dans l'image.
# Securite 2 : un utilisateur sans privileges (jamais root dans un conteneur)
RUN apk upgrade --no-cache \
 && addgroup -S app && adduser -S app -G app

# On recupere SEULEMENT le JAR depuis l'etape de build
COPY --from=build /app/target/securetask-api.jar app.jar
USER app

EXPOSE 8080

# Docker verifie lui-meme que l'application repond (etat "healthy" / "unhealthy")
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

# MaxRAMPercentage : la JVM respecte la limite memoire du conteneur
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
