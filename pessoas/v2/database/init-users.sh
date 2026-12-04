#!/bin/bash
set -e

for secret in "$IDENTITY_DB_PASSWORD" "$PEOPLE_DB_PASSWORD" "$HOSPITALIZATION_DB_PASSWORD" "$AUDIT_DB_PASSWORD" "$PHOTOS_DB_PASSWORD"; do
    if [[ ${#secret} -lt 20 || ! $secret =~ ^[a-zA-Z0-9._-]+$ ]]; then
        echo "Database passwords must contain at least 20 letters, digits, dots, underscores or hyphens." >&2
        exit 1
    fi
done

mysql --protocol=socket -uroot --password="$MYSQL_ROOT_PASSWORD" <<SQL
CREATE USER IF NOT EXISTS 'identity_app'@'%' IDENTIFIED BY '${IDENTITY_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'people_app'@'%' IDENTIFIED BY '${PEOPLE_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'hospitalization_app'@'%' IDENTIFIED BY '${HOSPITALIZATION_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'audit_app'@'%' IDENTIFIED BY '${AUDIT_DB_PASSWORD}';
CREATE USER IF NOT EXISTS 'photos_app'@'%' IDENTIFIED BY '${PHOTOS_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON identity_v2.* TO 'identity_app'@'%';
GRANT ALL PRIVILEGES ON people_v2.* TO 'people_app'@'%';
GRANT ALL PRIVILEGES ON hospitalization_v2.* TO 'hospitalization_app'@'%';
GRANT ALL PRIVILEGES ON audit_v2.* TO 'audit_app'@'%';
GRANT ALL PRIVILEGES ON photos_v2.* TO 'photos_app'@'%';
SQL