# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS ext
WORKDIR /src
COPY email-otp/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY email-otp/src ./src
RUN mvn -q -B package

FROM quay.io/keycloak/keycloak:26.8.4-2 AS builder
ENV KC_DB=postgres \
    KC_HEALTH_ENABLED=true \
    KC_METRICS_ENABLED=true \
    KC_FEATURES=passkeys \
    KC_CACHE=local
COPY --from=ext /src/target/authhub-email-otp-1.0.0.jar /opt/keycloak/providers/
RUN /opt/keycloak/bin/kc.sh build

FROM quay.io/keycloak/keycloak:26.8.4-2
COPY --from=builder /opt/keycloak/ /opt/keycloak/
COPY realm/authhub-realm.json /opt/keycloak/data/import/authhub-realm.json
USER 1000
EXPOSE 8080 9000
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
CMD ["start", "--optimized", "--import-realm"]
