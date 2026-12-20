# syntax=docker/dockerfile:1
# shipment-service image, the same way as acme-ecommerce's and identity-provider's: the jar is built
# and tested outside Docker (`./mvnw verify` at the repository root), so the image holds exactly
# the jar that passed the tests. Stage 1 splits it into Spring Boot layers; stage 2 runs them on a
# JRE as a non-root user.

FROM eclipse-temurin:25-jre AS layers
WORKDIR /workspace
COPY target/shipment-service-*.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
# Least to most frequently changing, so a code change rebuilds only the last layer.
COPY --from=layers /workspace/extracted/dependencies/ ./
COPY --from=layers /workspace/extracted/spring-boot-loader/ ./
COPY --from=layers /workspace/extracted/snapshot-dependencies/ ./
COPY --from=layers /workspace/extracted/application/ ./
USER app
EXPOSE 8086
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "application.jar"]
