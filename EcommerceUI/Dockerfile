FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
COPY pom.xml pom.xml
COPY EcommerceUI/pom.xml EcommerceUI/pom.xml
COPY EcommerceUI/src EcommerceUI/src
RUN apt-get update >/dev/null && apt-get install -y maven >/dev/null && mvn -f EcommerceUI/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/EcommerceUI/target/EcommerceUI-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 9080
ENTRYPOINT ["java","-jar","/app/app.jar"]
