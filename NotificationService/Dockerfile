FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY NotificationService/pom.xml NotificationService/pom.xml
COPY NotificationService/src NotificationService/src
RUN mvn -B -f NotificationService/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/NotificationService/target/NotificationService-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9040
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
