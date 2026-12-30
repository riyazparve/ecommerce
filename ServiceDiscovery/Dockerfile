FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY ServiceDiscovery/pom.xml ServiceDiscovery/pom.xml
COPY ServiceDiscovery/src ServiceDiscovery/src
RUN mvn -B -f ServiceDiscovery/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/ServiceDiscovery/target/ServiceDiscovery-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
