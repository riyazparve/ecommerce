FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY ProductCatalog/pom.xml ProductCatalog/pom.xml
COPY ProductCatalog/src ProductCatalog/src
RUN mvn -B -f ProductCatalog/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/ProductCatalog/target/ProductCatalog-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9020
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
