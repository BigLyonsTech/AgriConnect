#!/bin/sh
# Hosts such as Render give DATABASE_URL as postgresql://user:password@host/db.
# JDBC wants the login separately (DB_USERNAME, DB_PASSWORD), so keep only host/db.
set -e
if [ -n "$DATABASE_URL" ] && [ -z "$SPRING_DATASOURCE_URL" ]; then
  export SPRING_DATASOURCE_URL="jdbc:postgresql://${DATABASE_URL##*@}"
fi
exec java -jar app.jar
