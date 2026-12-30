FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml pom.xml
COPY PaymentService/pom.xml PaymentService/pom.xml
COPY PaymentService/src PaymentService/src
RUN mvn -B -f PaymentService/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/PaymentService/target/PaymentService-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 9030
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
