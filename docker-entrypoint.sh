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

# ── Démarrage WildFly ────────────────────────────────────────────────────────
echo "-> Démarrage de WildFly..."
exec /opt/jboss/wildfly/bin/standalone.sh \
    -b 0.0.0.0 \
    -Djboss.http.port=8080
