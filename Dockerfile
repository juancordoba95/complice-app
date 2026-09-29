# Etapa de build: Maven + JDK 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
# Primero solo el pom para cachear dependencias entre builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Etapa final: solo JRE 17
FROM eclipse-temurin:17-jre
WORKDIR /app
# Usuario sin privilegios
RUN useradd -r -u 1001 spring
USER spring
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
# MaxRAMPercentage para respetar el límite de memoria del contenedor (Render free)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
