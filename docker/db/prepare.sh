#!/bin/bash
# Runs on every start, before auth and world.
set -euo pipefail
quote() { printf "'%s'" "${1//\'/\'\'}"; }
export MYSQL_PWD="$MYSQL_PASSWORD"

# The changes of this server to the world: content/spells and content/world. On every start, so that an existing
# volume gets a new change too.
mysql -h db -u"$MYSQL_USER" tbcmangos < /server-changes.sql
echo "tbc: server changes applied"

# The client connects to realmlist.address:port after choosing the realm, so they follow .env.
mysql -h db -u"$MYSQL_USER" tbcrealmd -e "UPDATE realmlist
    SET name=$(quote "$REALM_NAME"), address=$(quote "$REALM_ADDRESS"), port=$((REALM_PORT)) WHERE id=1"
echo "tbc: realm $REALM_NAME at $REALM_ADDRESS:$REALM_PORT"
