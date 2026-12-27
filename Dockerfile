# ─── Étape 1 : compilation Maven ───────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY backend/ backend/

# Désactive la vérification SSL spécifique aux certificats Windows (jvm.config local)
# et compile le WAR
RUN echo "" > backend/.mvn/jvm.config && \
    mvn -q -f backend/pom.xml clean package -DskipTests

# Télécharge le driver PostgreSQL directement avec wget
RUN apt-get update -qq && apt-get install -y -qq wget && \
    mkdir -p /tmp/pg-driver && \
    wget -q -O /tmp/pg-driver/postgresql-42.7.15.jar \
    "https://repo.maven.apache.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar"

# ─── Étape 2 : image WildFly ────────────────────────────────────────────────────
FROM quay.io/wildfly/wildfly:41.0.0.Final-jdk21

# Copie du driver depuis l'étape build
COPY --from=build /tmp/pg-driver/postgresql-42.7.15.jar /tmp/postgresql.jar

# Installation du module PostgreSQL + datasource + sécurité Jakarta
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

# Script de démarrage + installation postgresql-client pour les migrations
COPY docker-entrypoint.sh /opt/docker-entrypoint.sh
USER root
RUN chmod +x /opt/docker-entrypoint.sh && \
    apt-get update -qq && apt-get install -y -qq postgresql-client && \
    rm -rf /var/lib/apt/lists/*
USER jboss

EXPOSE 8080

ENTRYPOINT ["/opt/docker-entrypoint.sh"]
