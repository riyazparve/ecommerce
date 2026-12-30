FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY CartService/pom.xml CartService/pom.xml
COPY CartService/src CartService/src
RUN mvn -B -f CartService/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/CartService/target/CartService-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9050
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
