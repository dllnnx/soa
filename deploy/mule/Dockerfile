FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build/mule-integration
COPY movies-service/src/main/resources/wsdl/ /build/movies-service/src/main/resources/wsdl/
COPY mule-integration/ .
RUN --mount=type=cache,target=/root/.m2/repository mvn -B -ntp package

FROM eclipse-temurin:17-jre-jammy
ENV MULE_HOME=/opt/mule
RUN apt-get update && apt-get install -y --no-install-recommends curl unzip && rm -rf /var/lib/apt/lists/* \
    && curl --fail --location --retry 3 \
    "https://repository.mulesoft.org/releases/org/mule/distributions/mule-standalone/4.9.0/mule-standalone-4.9.0.zip" \
    -o /tmp/mule.zip \
    && echo "69f3e997f4305a1e3c1c7c966a48494f64f19fd3d75ea5772e5c4d32c44edf03  /tmp/mule.zip" | sha256sum -c - \
    && unzip -q /tmp/mule.zip -d /opt \
    && mv "/opt/mule-standalone-4.9.0" /opt/mule \
    && sed -i -e 's/^wrapper.java.initmemory=.*/wrapper.java.initmemory=128/' \
        -e 's/^wrapper.java.maxmemory=.*/wrapper.java.maxmemory=512/' /opt/mule/conf/wrapper.conf \
    && rm /tmp/mule.zip \
    && groupadd -r mule && useradd -r -g mule mule && chown -R mule:mule /opt/mule
COPY --from=build --chown=mule:mule /build/mule-integration/target/movies-mule-*-mule-application.jar /opt/mule/apps/movies-mule.jar
USER mule
ENTRYPOINT ["/opt/mule/bin/mule", "console"]
