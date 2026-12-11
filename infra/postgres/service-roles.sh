#!/bin/sh
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : infra/postgres
#  File       : service-roles.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Gives every business service its own PostgreSQL login that
#               owns its own database and cannot connect to any other one
#               (least privilege on the shared instance). Run on every
#               "docker compose up" by the one-shot postgres-roles service;
#               idempotent, so it also converts an existing volume (moves
#               table ownership from the bootstrap user to the service role)
#               and applies password changes from .env.
#  Design ref : CWK1 Fig. 2 (database per service), TRD Section 10 and 14,
#               ADR-P3, Remediation R04
#  Traces to  : S-3, C-4, NFR2
# ============================================================================
# Connection: PGHOST, PGUSER (the bootstrap superuser) and PGPASSWORD.
# Passwords: AUTH_DB_PASSWORD ... AUDIT_DB_PASSWORD, read inside psql with
# \getenv so they never appear on a command line. Nothing secret is printed.
set -eu

SERVICES="auth patient staff imaging workflow diagnosis billing audit"

for service in $SERVICES; do
  role="${service}_svc"
  database="${service}_db"
  password_variable="$(echo "$service" | tr '[:lower:]' '[:upper:]')_DB_PASSWORD"
  eval "password_value=\${$password_variable:-}"
  if [ -z "$password_value" ]; then
    echo "service-roles: $password_variable is not set" >&2
    exit 1
  fi

  # Role, password and database-level rights (run in the maintenance DB).
  psql -X -q -v ON_ERROR_STOP=1 -d postgres \
       -v role="$role" -v database="$database" -v password_variable="$password_variable" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN', :'role')
 WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'role') \gexec
\getenv service_password :password_variable
ALTER ROLE :"role" WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS
      PASSWORD :'service_password';
\unset service_password
ALTER DATABASE :"database" OWNER TO :"role";
-- Only the owning service (and the bootstrap superuser) may connect.
REVOKE ALL ON DATABASE :"database" FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE :"database" TO :"role";
SQL

  # Objects created before this script ran (an existing volume) move to the
  # service role. Sequences owned by a table column move with their table.
  psql -X -q -v ON_ERROR_STOP=1 -d "$database" -v role="$role" <<'SQL'
SELECT format('ALTER TABLE %I.%I OWNER TO %I', namespace.nspname, relation.relname, :'role')
  FROM pg_class relation
  JOIN pg_namespace namespace ON namespace.oid = relation.relnamespace
 WHERE namespace.nspname = 'public'
   AND relation.relkind IN ('r', 'p', 'v', 'm', 'f')
   AND pg_get_userbyid(relation.relowner) <> :'role' \gexec
SELECT format('ALTER SEQUENCE %I.%I OWNER TO %I', namespace.nspname, relation.relname, :'role')
  FROM pg_class relation
  JOIN pg_namespace namespace ON namespace.oid = relation.relnamespace
 WHERE namespace.nspname = 'public'
   AND relation.relkind = 'S'
   AND pg_get_userbyid(relation.relowner) <> :'role'
   AND NOT EXISTS (SELECT 1 FROM pg_depend dependency
                    WHERE dependency.classid = 'pg_class'::regclass
                      AND dependency.objid = relation.oid
                      AND dependency.deptype IN ('a', 'i')) \gexec
SQL
  echo "service-roles: $role owns $database"
done
