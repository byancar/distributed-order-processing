FROM maven:3.9.12-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml .
COPY messaging/pom.xml messaging/
COPY security/pom.xml security/
COPY orders/pom.xml orders/
COPY inventory/pom.xml inventory/
COPY shipping/pom.xml shipping/
COPY carrier/pom.xml carrier/
COPY messaging/src messaging/src
COPY security/src security/src
COPY orders/src orders/src
COPY inventory/src inventory/src
COPY shipping/src shipping/src
COPY carrier/src carrier/src
RUN mvn -B -q package -DskipTests

FROM build AS test
CMD ["mvn", "-B", "verify"]

FROM build AS package
RUN mvn -B -q dependency:copy -N -Dartifact=io.opentelemetry.javaagent:opentelemetry-javaagent:2.21.0 -DoutputDirectory=/otel

FROM eclipse-temurin:25-jre AS runtime
LABEL org.opencontainers.image.source="https://github.com/byancar/distributed-order-processing"
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=package /workspace/orders/target/orders.jar orders.jar
COPY --from=package /workspace/inventory/target/inventory.jar inventory.jar
COPY --from=package /workspace/shipping/target/shipping.jar shipping.jar
COPY --from=package /workspace/carrier/target/carrier.jar carrier.jar
COPY --from=package /otel/opentelemetry-javaagent-2.21.0.jar otel.jar
USER 1000:1000
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -javaagent:/app/otel.jar -jar /app/${SERVICE}.jar"]
