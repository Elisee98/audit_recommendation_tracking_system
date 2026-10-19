FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Install the shared library first.
COPY rra-common/pom.xml rra-common/pom.xml
COPY rra-common/src rra-common/src
RUN mvn -q -B -f rra-common/pom.xml -DskipTests install

# Resolve and build this service against the installed shared library.
COPY ops-service/pom.xml ops-service/pom.xml
RUN mvn -q -B -f ops-service/pom.xml -DskipTests dependency:go-offline
COPY ops-service/src ops-service/src
RUN mvn -q -B -f ops-service/pom.xml -DskipTests package
FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache postgresql16-client
WORKDIR /app
COPY --from=build /workspace/ops-service/target/*.jar app.jar
EXPOSE 8088
ENTRYPOINT ["java", "-jar", "app.jar"]
