# ---- Étape 1 : build Maven (aucun JDK/Maven requis sur la machine hôte)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---- Étape 2 : image d'exécution légère (JRE uniquement, utilisateur non root)
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S medibook && adduser -S medibook -G medibook && apk add --no-cache curl
WORKDIR /app
COPY --from=build /app/target/utilisateurs-service.jar app.jar
USER medibook
EXPOSE 8086
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
