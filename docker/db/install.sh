#!/bin/bash
# Fills the databases in the order of tbc-db/InstallFullDB.sh (spec/04-persistence/content-vs-schema.md),
# without the locales: the client is enUS. The MySQL entrypoint runs this once, before the port opens.
# /import/<database>.sql or .sql.gz replaces the standard content of that database.
set -Eeuo pipefail
shopt -s nullglob
trap 'echo "tbc: install FAILED at: $BASH_COMMAND" >&2
      echo "tbc: fix the cause, remove the new database volume and start again (docker/README.md)" >&2' ERR

CORE=/sql/mangos
CONTENT=/sql/tbc-db
export MYSQL_PWD="$MYSQL_ROOT_PASSWORD"

sql() { mysql --protocol=socket -uroot --default-character-set=utf8mb4 "$@"; }

load() { # database, files...
  local db=$1 file
  shift
  for file in "$@"; do
    echo "tbc: $db < $file"
    case "$file" in
      *.gz) gunzip -c "$file" | sql "$db" ;;
      *) sql "$db" < "$file" ;;
    esac
  done
}

# Core updates newer than the revision that the loaded schema carries as a column name,
# such as required_s2492_01_mangos_gobject_near_link.
core_updates() { # database, folder, version table
  local db=$1 folder=$2 table=$3 current file name
  current=$(sql -N -e "SELECT COLUMN_NAME FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA='$db' AND TABLE_NAME='$table' AND COLUMN_NAME LIKE 'required\_%'")
  current=${current#required_}
  [ -n "$current" ]
  for file in "$CORE/updates/$folder"/s*.sql; do
    name=$(basename "$file")
    if [[ "${name:0:8}" > "${current:0:8}" ]]; then
      load "$db" "$file"
    fi
  done
}

install_realmd() {
  load tbcrealmd "$CORE/base/realmd.sql"
  core_updates tbcrealmd realmd realmd_db_version
}

install_logs() {
  load tbclogs "$CORE/base/logs.sql"
  core_updates tbclogs logs logs_db_version
}

install_mangos() {
  local dump=("$CONTENT"/Full_DB/TBCDB_*.sql.gz)
  echo "tbc: world dumps found: ${#dump[@]}"
  [ ${#dump[@]} -eq 1 ]
  load tbcmangos "$CORE/base/mangos.sql" "${dump[0]}" \
      "$CONTENT"/Updates/[0-9]*.sql "$CONTENT"/Updates/Instances/[0-9]*.sql
  core_updates tbcmangos mangos db_version
  load tbcmangos "$CORE"/base/dbc/original_data/*.sql "$CORE"/base/dbc/cmangos_fixes/*.sql \
      "$CORE"/scriptdev2/*.sql "$CONTENT/ACID/acid_tbc.sql" "$CONTENT/utilities/cmangos_custom.sql"
}

for name in realmd logs mangos; do
  db=tbc$name
  sql -e "CREATE DATABASE $db DEFAULT CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci;
          GRANT ALL PRIVILEGES ON $db.* TO '$MYSQL_USER'@'%'"
  export_file=(/import/$db.sql /import/$db.sql.gz)
  if [ -f "${export_file[0]}" ]; then
    load "$db" "${export_file[0]}"
  elif [ -f "${export_file[1]}" ]; then
    load "$db" "${export_file[1]}"
  else
    "install_$name"
  fi
done

# The characters. The world makes its own tables here (docs/game-database.md).
sql -e "CREATE DATABASE tbcgame DEFAULT CHARACTER SET utf8mb4;
        GRANT ALL PRIVILEGES ON tbcgame.* TO '$MYSQL_USER'@'%'"
for file in /import/tbcgame.sql /import/tbcgame.sql.gz; do
  [ -f "$file" ] || continue
  load tbcgame "$file"
done

# Characters from before that: loaded as they are, for the converter (docker/README.md).
for file in /import/tbccharacters.sql /import/tbccharacters.sql.gz; do
  [ -f "$file" ] || continue
  sql -e "CREATE DATABASE IF NOT EXISTS tbccharacters DEFAULT CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci;
          GRANT SELECT ON tbccharacters.* TO '$MYSQL_USER'@'%'"
  load tbccharacters "$file"
done

touch /var/lib/mysql/tbc-installed
echo "tbc: databases ready"
