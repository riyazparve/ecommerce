FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY UserAuthService/pom.xml UserAuthService/pom.xml
COPY UserAuthService/src UserAuthService/src
RUN mvn -B -f UserAuthService/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/UserAuthService/target/UserAuthService-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9010
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
