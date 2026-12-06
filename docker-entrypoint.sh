#!/bin/sh
set -e

PROFILE_ARG=""

case "$DB_URL" in
  ""|*localhost*|*127.0.0.1*)
    if [ -n "$DATABASE_URL" ]; then
      export DB_URL=$(printf '%s' "$DATABASE_URL" | sed -E 's#^postgres(ql)?://[^:]+:[^@]+@#jdbc:postgresql://#')
      export DB_USERNAME=$(printf '%s' "$DATABASE_URL" | sed -E 's#^postgres(ql)?://([^:]+):.*#\2#')
      export DB_PASSWORD=$(printf '%s' "$DATABASE_URL" | sed -E 's#^postgres(ql)?://[^:]+:([^@]+)@.*#\2#')
      echo "Configured PostgreSQL datasource from DATABASE_URL."
    else
      echo "No external DB_URL configured; starting with embedded H2 database (cloud-demo profile)."
      PROFILE_ARG="-Dspring.profiles.active=cloud-demo"
    fi
    ;;
esac

exec java -Djava.awt.headless=true $PROFILE_ARG -jar /app/app.jar
