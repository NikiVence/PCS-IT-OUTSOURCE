#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
if [ ! -f .env ]; then cp .env.example .env; fi
if ! grep -q '^JWT_SECRET_BASE64=.' .env; then
    jwt_secret=$(openssl rand -base64 32)
    sed -i.bak '/^JWT_SECRET_BASE64=/d' .env
    printf '\nJWT_SECRET_BASE64=%s\n' "$jwt_secret" >> .env
    rm -f .env.bak
fi
if ! grep -q '^APP_DEMO_ADMIN_PASSWORD=.' .env; then
    sed -i.bak '/^APP_DEMO_ENABLED=/d' .env
    rm -f .env.bak
    admin_password=$(openssl rand -hex 12)
    client_password=$(openssl rand -hex 12)
    executor_password=$(openssl rand -hex 12)
    printf '\nAPP_DEMO_ENABLED=true\nAPP_DEMO_ADMIN_PASSWORD=%s\nAPP_DEMO_CLIENT_PASSWORD=%s\nAPP_DEMO_EXECUTOR_PASSWORD=%s\n' "$admin_password" "$client_password" "$executor_password" >> .env
    printf 'Local demonstration accounts\ndemo_admin=%s\ndemo_client=%s\ndemo_executor=%s\n' "$admin_password" "$client_password" "$executor_password" > demo-credentials.txt
fi
if [ "${1:-docker}" = local ]; then
    docker compose --env-file .env up -d --wait db
    set -a
    . ./.env
    set +a
    export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
    export MAVEN_OPTS="${MAVEN_OPTS:-} -Djava.net.preferIPv4Stack=true"
    if command -v mvn >/dev/null 2>&1; then
        mvn -B -ntp -Dmaven.repo.local="$(pwd)/../.m2/repository" package
    else
        "/Applications/IntelliJ IDEA.app/Contents/plugins/maven-plugin/lib/maven3/bin/mvn" -B -ntp -Dmaven.repo.local="$(pwd)/../.m2/repository" package
    fi
    exec "$JAVA_HOME/bin/java" -jar target/it-outsource-backend-1.0-SNAPSHOT.jar --server.address=127.0.0.1
fi
docker compose --env-file .env up -d --build --wait
printf '\nOpen http://localhost:8080/ · passwords are in backend/demo-credentials.txt\n'
