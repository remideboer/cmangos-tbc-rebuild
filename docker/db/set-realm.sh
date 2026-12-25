#!/bin/bash
# The client connects to realmlist.address:port after choosing the realm, so they follow .env on every start.
set -euo pipefail
quote() { printf "'%s'" "${1//\'/\'\'}"; }
export MYSQL_PWD="$MYSQL_PASSWORD"
mysql -h db -u"$MYSQL_USER" tbcrealmd -e "UPDATE realmlist
    SET name=$(quote "$REALM_NAME"), address=$(quote "$REALM_ADDRESS"), port=$((REALM_PORT)) WHERE id=1"
echo "tbc: realm $REALM_NAME at $REALM_ADDRESS:$REALM_PORT"
