FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY OrderManagementService/pom.xml OrderManagementService/pom.xml
COPY OrderManagementService/src OrderManagementService/src
RUN mvn -B -f OrderManagementService/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/OrderManagementService/target/OrderManagementService-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9060
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
