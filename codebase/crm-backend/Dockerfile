# ─────────────────────────────────────────────────────────────
# Stage 1: Build
# ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /workspace

# Copy Maven wrapper and POM hierarchy first (layer-cache friendly)
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY crm-common/pom.xml      crm-common/pom.xml
COPY crm-account/pom.xml     crm-account/pom.xml
COPY crm-lead/pom.xml        crm-lead/pom.xml
COPY crm-opportunity/pom.xml crm-opportunity/pom.xml
COPY crm-activity/pom.xml    crm-activity/pom.xml
COPY crm-bootstrap/pom.xml   crm-bootstrap/pom.xml

RUN chmod +x mvnw && ./mvnw dependency:go-offline -B -q

# Copy source and build
COPY crm-common/src      crm-common/src
COPY crm-account/src     crm-account/src
COPY crm-lead/src        crm-lead/src
COPY crm-opportunity/src crm-opportunity/src
COPY crm-activity/src    crm-activity/src
COPY crm-bootstrap/src   crm-bootstrap/src

RUN ./mvnw package -DskipTests -B -q \
    && mkdir -p crm-bootstrap/target/dependency \
    && (cd crm-bootstrap/target/dependency && jar -xf ../crm-bootstrap-*.jar)

# ─────────────────────────────────────────────────────────────
# Stage 2: Runtime
# ─────────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

LABEL org.opencontainers.image.title="Enterprise CRM API"
LABEL org.opencontainers.image.vendor="ideas2it"

# Non-root user
RUN addgroup -S crm && adduser -S crm -G crm

WORKDIR /app

# Layered JAR extraction (speeds up image pull on partial updates)
ARG DEPENDENCY=/workspace/crm-bootstrap/target/dependency
COPY --from=build ${DEPENDENCY}/BOOT-INF/lib    ./BOOT-INF/lib
COPY --from=build ${DEPENDENCY}/META-INF        ./META-INF
COPY --from=build ${DEPENDENCY}/BOOT-INF/classes ./BOOT-INF/classes

# Log volume
RUN mkdir -p /var/log/crm && chown crm:crm /var/log/crm

USER crm

ENV JAVA_OPTS="-XX:+UseZGC -XX:MaxRAMPercentage=75 -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS} -cp BOOT-INF/classes:BOOT-INF/lib/* com.enterprise.crm.CrmApplication"]
