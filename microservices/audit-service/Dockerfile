FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Install the shared library first.
COPY rra-common/pom.xml rra-common/pom.xml
COPY rra-common/src rra-common/src
RUN mvn -q -B -f rra-common/pom.xml -DskipTests install

# Resolve and build this service against the installed shared library.
COPY audit-service/pom.xml audit-service/pom.xml
RUN mvn -q -B -f audit-service/pom.xml -DskipTests dependency:go-offline
COPY audit-service/src audit-service/src
RUN mvn -q -B -f audit-service/pom.xml -DskipTests package
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /workspace/audit-service/target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
