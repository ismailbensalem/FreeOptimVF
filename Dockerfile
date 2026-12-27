# ─── Étape 1 : compilation Maven ───────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY backend/ backend/
RUN mvn -q -f backend/pom.xml clean package -DskipTests
# Résultat : backend/target/fretoptim.war

# ─── Étape 2 : image WildFly prête pour la production ──────────────────────────
FROM quay.io/wildfly/wildfly:41.0.0.Final-jdk21

# Pilote PostgreSQL 42.7.15
ARG PG_DRIVER_VERSION=42.7.15
RUN curl -sSf -o /tmp/postgresql.jar \
    "https://repo.maven.apache.org/maven2/org/postgresql/postgresql/${PG_DRIVER_VERSION}/postgresql-${PG_DRIVER_VERSION}.jar"

# Installation du module PostgreSQL dans WildFly
RUN /opt/jboss/wildfly/bin/jboss-cli.sh \
    "embed-server --server-config=standalone.xml --std-out=discard, \
     module add --name=org.postgresql --resources=/tmp/postgresql.jar --dependencies=javax.api,jakarta.transaction.api, \
     /subsystem=datasources/jdbc-driver=postgresql:add(driver-name=postgresql,driver-module-name=org.postgresql,driver-xa-datasource-class-name=org.postgresql.xa.PGXADataSource), \
     /subsystem=datasources/data-source=FretOptimDS:add(jndi-name=java:jboss/datasources/FretOptimDS,driver-name=postgresql,connection-url=\${env.FRETOPTIM_DB_URL},user-name=\${env.FRETOPTIM_DB_USER},password=\${env.FRETOPTIM_DB_PASSWORD},min-pool-size=1,max-pool-size=20,validate-on-match=true,background-validation=false,valid-connection-checker-class-name=org.jboss.jca.adapters.jdbc.extensions.postgres.PostgreSQLValidConnectionChecker,exception-sorter-class-name=org.jboss.jca.adapters.jdbc.extensions.postgres.PostgreSQLExceptionSorter), \
     /subsystem=undertow/application-security-domain=other:write-attribute(name=integrated-jaspi,value=false), \
     stop-embedded-server"

# Copie du WAR compilé
COPY --from=build /app/backend/target/fretoptim.war /opt/jboss/wildfly/standalone/deployments/

# Copie des migrations SQL
COPY database/migrations/ /opt/migrations/

# Script de démarrage (migrations + WildFly)
COPY docker-entrypoint.sh /opt/docker-entrypoint.sh
USER root
RUN chmod +x /opt/docker-entrypoint.sh
USER jboss

EXPOSE 8080

ENTRYPOINT ["/opt/docker-entrypoint.sh"]
