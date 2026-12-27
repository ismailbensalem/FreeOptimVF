-- FretOptim : creation du role applicatif et des bases (a executer avec un super-utilisateur).
-- Script idempotent : il peut etre relance sans erreur.
-- Variables psql attendues : db_user, db_password, db_name, db_test_name

\set ON_ERROR_STOP on

-- Role applicatif (cree s'il n'existe pas, mot de passe synchronise avec .env)
SELECT format('CREATE ROLE %I LOGIN', :'db_user')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'db_user') \gexec

SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L', :'db_user', :'db_password') \gexec

-- Base principale
SELECT format('CREATE DATABASE %I OWNER %I ENCODING %L TEMPLATE template0', :'db_name', :'db_user', 'UTF8')
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db_name') \gexec

-- Base reservee aux tests automatises
SELECT format('CREATE DATABASE %I OWNER %I ENCODING %L TEMPLATE template0', :'db_test_name', :'db_user', 'UTF8')
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'db_test_name') \gexec
