FROM eclipse-temurin:25-jdk AS java25

FROM eclipse-temurin:21-jdk AS build
COPY --from=java25 /opt/java/openjdk /opt/java/jdk25
ENV JDK25_HOME=/opt/java/jdk25
WORKDIR /workspace
COPY --chmod=755 gradlew ./
COPY gradle/wrapper gradle/wrapper
RUN ./gradlew --version
COPY settings.gradle build.gradle gradle.properties ./
COPY messaging/build.gradle messaging/
COPY security/build.gradle security/
COPY orders/build.gradle orders/
COPY inventory/build.gradle inventory/
COPY shipping/build.gradle shipping/
COPY carrier/build.gradle carrier/
COPY messaging/src messaging/src
COPY security/src security/src
COPY orders/src orders/src
COPY inventory/src inventory/src
COPY shipping/src shipping/src
COPY carrier/src carrier/src
RUN ./gradlew --no-daemon --console=plain assemble testClasses

FROM build AS test
CMD ["./gradlew", "--no-daemon", "--console=plain", "build"]

FROM build AS package
RUN ./gradlew --no-daemon --console=plain copyOtelAgent

FROM eclipse-temurin:25-jre AS runtime
LABEL org.opencontainers.image.source="https://github.com/byancar/distributed-order-processing"
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=package /workspace/orders/build/libs/orders.jar orders.jar
COPY --from=package /workspace/inventory/build/libs/inventory.jar inventory.jar
COPY --from=package /workspace/shipping/build/libs/shipping.jar shipping.jar
COPY --from=package /workspace/carrier/build/libs/carrier.jar carrier.jar
COPY --from=package /workspace/build/otel/otel.jar otel.jar
USER 1000:1000
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -javaagent:/app/otel.jar -jar /app/${SERVICE}.jar"]
