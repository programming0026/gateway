# ---- Build stage: compiles the application with Maven and Java 21 ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Download the dependencies first so this layer is cached until the pom changes
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- Runtime stage: only the JRE and the application jar ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /workspace

RUN addgroup -S security && adduser -S security -G security
COPY --from=build /build/target/*.jar app.jar
USER security

ENV JAVA_OPTS=""
EXPOSE 9091
ENTRYPOINT [ "sh", "-c", "exec java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -jar /workspace/app.jar" ]
