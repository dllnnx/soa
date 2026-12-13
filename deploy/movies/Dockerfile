FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml moviesApi.yaml ./
COPY movies-service/pom.xml movies-service/pom.xml
COPY movies-service/src movies-service/src
RUN mvn -B -f movies-service/pom.xml package

FROM quay.io/wildfly/wildfly:35.0.1.Final-jdk17
COPY --from=build --chown=jboss:root /build/movies-service/target/movies.war /opt/jboss/wildfly/standalone/deployments/movies.war
