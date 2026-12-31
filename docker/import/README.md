# Existing databases to take over

A file here named `<database>.sql` or `<database>.sql.gz` replaces the standard content of that database, on the
first start with an empty volume only. The names: `tbcrealmd` (accounts), `tbcgame` (characters), `tbcmangos` (world) and
`tbclogs`. A database without a file gets the standard content.

A `tbccharacters` of before December 2026 is loaded beside them and has to be converted after the start.

Take `tbcrealmd` and the characters together: characters refer to account ids.

Git ignores everything here except this file, because an export contains accounts and characters.
Steps: [../README.md](../README.md#take-over-existing-databases).
