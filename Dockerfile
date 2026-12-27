# ─── Étape 1 : compilation Maven ───────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY backend/ backend/

# Neutralise le jvm.config Windows-ROOT (incompatible Linux)
RUN echo "" > backend/.mvn/jvm.config && \
    mvn -q -f backend/pom.xml clean package -DskipTests

# Télécharge le driver PostgreSQL avec wget
RUN apt-get update -qq && apt-get install -y -qq wget && \
    mkdir -p /tmp/pg-driver && \
    wget -q -O /tmp/pg-driver/postgresql-42.7.15.jar \
    "https://repo.maven.apache.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar"

# ─── Étape 2 : image WildFly ────────────────────────────────────────────────────
FROM quay.io/wildfly/wildfly:41.0.0.Final-jdk21

# Copie du driver PostgreSQL
COPY --from=build /tmp/pg-driver/postgresql-42.7.15.jar /tmp/postgresql.jar

# Script CLI de configuration WildFly
COPY wildfly-docker-setup.cli /tmp/wildfly-docker-setup.cli

# Configuration WildFly via script CLI
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/wildfly-docker-setup.cli

# Copie du WAR compilé
COPY --from=build /app/backend/target/fretoptim.war /opt/jboss/wildfly/standalone/deployments/

# Copie des migrations SQL
COPY database/migrations/ /opt/migrations/

# Script de démarrage + postgresql-client pour les migrations
COPY docker-entrypoint.sh /opt/docker-entrypoint.sh
USER root
RUN chmod +x /opt/docker-entrypoint.sh && \
    microdnf install -y postgresql && \
    microdnf clean all && \
    mkdir -p /opt/uploads && \
    chown -R jboss:jboss /opt/uploads /opt/migrations /opt/docker-entrypoint.sh
USER jboss

EXPOSE 8080

ENTRYPOINT ["/opt/docker-entrypoint.sh"]
