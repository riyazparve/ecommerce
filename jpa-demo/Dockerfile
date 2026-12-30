FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY jpa-demo/pom.xml jpa-demo/pom.xml
COPY jpa-demo/src jpa-demo/src
RUN mvn -B -f jpa-demo/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/jpa-demo/target/jpa-demo-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9070
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
