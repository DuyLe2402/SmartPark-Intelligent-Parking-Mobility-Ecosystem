# Multi-stage Dockerfile for SmartPark Server (Java 21, Spring Boot Modular Monolith)
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B
COPY src src
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app
RUN addgroup -S smartpark && adduser -S smartpark -G smartpark
COPY --from=build /app/target/*.jar app.jar
USER smartpark
EXPOSE 8080
ENV TZ=UTC
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
