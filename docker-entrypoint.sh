#!/bin/bash
set -e

# ── Vérification des variables obligatoires ─────────────────────────────────
for var in FRETOPTIM_DB_URL FRETOPTIM_DB_USER FRETOPTIM_DB_PASSWORD FRETOPTIM_JWT_SECRET; do
    if [ -z "${!var}" ]; then
        echo "ERREUR : variable d'environnement $var manquante"
        exit 1
    fi
done

# ── Valeurs par défaut ───────────────────────────────────────────────────────
export FRETOPTIM_UPLOAD_DIR="${FRETOPTIM_UPLOAD_DIR:-/opt/uploads}"
export FRETOPTIM_UPLOAD_MAX_MB="${FRETOPTIM_UPLOAD_MAX_MB:-5}"
export FRETOPTIM_MAIL_MODE="${FRETOPTIM_MAIL_MODE:-log}"
export FRETOPTIM_DEMO_ACCOUNTS="${FRETOPTIM_DEMO_ACCOUNTS:-true}"
export FRETOPTIM_CORS_ORIGIN="${FRETOPTIM_CORS_ORIGIN:-*}"

mkdir -p "$FRETOPTIM_UPLOAD_DIR"

# ── Attente PostgreSQL ───────────────────────────────────────────────────────
# Extrait host:port depuis FRETOPTIM_DB_URL (jdbc:postgresql://host:port/db)
DB_HOST=$(echo "$FRETOPTIM_DB_URL" | sed -E 's|jdbc:postgresql://([^:/]+).*|\1|')
DB_PORT=$(echo "$FRETOPTIM_DB_URL" | sed -E 's|jdbc:postgresql://[^:]+:([0-9]+).*|\1|')
DB_PORT="${DB_PORT:-5432}"

echo "-> Attente de PostgreSQL ($DB_HOST:$DB_PORT)..."
for i in $(seq 1 30); do
    if pg_isready -h "$DB_HOST" -p "$DB_PORT" -U "$FRETOPTIM_DB_USER" -q 2>/dev/null; then
        echo "   PostgreSQL prêt."
        break
    fi
    if [ "$i" -eq 30 ]; then
        echo "ERREUR : PostgreSQL inaccessible après 30 tentatives"
        exit 1
    fi
    sleep 2
done

# ── Migrations SQL ───────────────────────────────────────────────────────────
DB_NAME=$(echo "$FRETOPTIM_DB_URL" | sed -E 's|.*://[^/]+/([^?]+).*|\1|')
export PGPASSWORD="$FRETOPTIM_DB_PASSWORD"

echo "-> Application des migrations SQL..."
psql -h "$DB_HOST" -p "$DB_PORT" -U "$FRETOPTIM_DB_USER" -d "$DB_NAME" -q \
    -c "CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, description TEXT NOT NULL, date_application TIMESTAMPTZ NOT NULL DEFAULT now());"

APPLIED=$(psql -h "$DB_HOST" -p "$DB_PORT" -U "$FRETOPTIM_DB_USER" -d "$DB_NAME" -t -A \
    -c "SELECT version FROM schema_version;" 2>/dev/null || echo "")

for f in $(ls /opt/migrations/V*.sql 2>/dev/null | sort); do
    filename=$(basename "$f")
    if [[ "$filename" =~ ^V([0-9]+)__(.+)\.sql$ ]]; then
        version="${BASH_REMATCH[1]}"
        description="${BASH_REMATCH[2]//_/ }"
        version_int=$((10#$version))
        if echo "$APPLIED" | grep -qx "$version_int"; then
            continue
        fi
        echo "   -> Migration V$version : $filename"
        psql -h "$DB_HOST" -p "$DB_PORT" -U "$FRETOPTIM_DB_USER" -d "$DB_NAME" -q \
            --single-transaction -v ON_ERROR_STOP=1 -f "$f" \
            -c "INSERT INTO schema_version (version, description) VALUES ($version_int, '$description');"
    fi
done

unset PGPASSWORD
echo "-> Migrations terminées."

# ── Démarrage WildFly ────────────────────────────────────────────────────────
echo "-> Démarrage de WildFly..."
exec /opt/jboss/wildfly/bin/standalone.sh \
    -b 0.0.0.0 \
    -Djboss.http.port=8080
