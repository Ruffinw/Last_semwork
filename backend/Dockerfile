FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache wget
RUN addgroup -S finwise && adduser -S finwise -G finwise
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
USER finwise
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

