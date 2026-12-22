# =============================================================================
# Backend — build multi-stage
# Stage 1: compila con Maven + JDK 17. Stage 2: imagen JRE ligera.
# =============================================================================
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Primero los POMs para aprovechar la caché de dependencias de Maven.
COPY pom.xml ./
COPY .mvn .mvn
COPY checkstyle.xml ./
RUN mvn -B -ntp dependency:go-offline

COPY src src
RUN mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app

# Usuario sin privilegios (buena práctica de contenedores).
RUN addgroup --system app && adduser --system --ingroup app app
COPY --from=build /build/target/*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]