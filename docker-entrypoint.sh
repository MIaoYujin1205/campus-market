#!/bin/sh
set -eu

# Railway and Docker named volumes are mounted as root. Make both writable
# locations owned by the unprivileged runtime user before dropping privileges.
DATA_DIR="${APP_DATA_DIR:-/data}"
UPLOAD_DIR="${APP_UPLOAD_DIR:-/data/uploads}"

mkdir -p "$DATA_DIR" "$UPLOAD_DIR"

if [ "$(id -u)" = "0" ]; then
  chown -R 65534:65534 "$DATA_DIR" "$UPLOAD_DIR"
  exec setpriv --reuid=65534 --regid=65534 --clear-groups \
    java ${JAVA_OPTS:-} -jar /app/app.jar
fi

exec java ${JAVA_OPTS:-} -jar /app/app.jar
