# ---- Étape 1 : build Maven ; le cache des dépendances est partagé entre les constructions
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q package -DskipTests

# ---- Étape 2 : image d'exécution légère (JRE uniquement, utilisateur non root)
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S medibook && adduser -S medibook -G medibook
WORKDIR /app
COPY --from=build /app/target/analytique-service.jar app.jar
USER medibook
EXPOSE 8088
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
