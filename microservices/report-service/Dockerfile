FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Install the shared library first.
COPY rra-common/pom.xml rra-common/pom.xml
COPY rra-common/src rra-common/src
RUN mvn -q -B -f rra-common/pom.xml -DskipTests install

# Resolve and build this service against the installed shared library.
COPY report-service/pom.xml report-service/pom.xml
RUN mvn -q -B -f report-service/pom.xml -DskipTests dependency:go-offline
COPY report-service/src report-service/src
RUN mvn -q -B -f report-service/pom.xml -DskipTests package
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /workspace/report-service/target/*.jar app.jar
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "app.jar"]
