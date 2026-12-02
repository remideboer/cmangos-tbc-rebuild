"""Generate schema-catalog.yaml from mangos-tbc sql/base dumps."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SQL = ROOT / "mangos-tbc" / "sql" / "base"
OUT = Path(__file__).resolve().parent / "schema-catalog.yaml"

FILES = {
    "tbcrealmd": SQL / "realmd.sql",
    "tbcmangos": SQL / "mangos.sql",
    "tbccharacters": SQL / "characters.sql",
    "tbclogs": SQL / "logs.sql",
}

create_head_re = re.compile(
    r"CREATE TABLE\s+(?:IF NOT EXISTS\s+)?[`']?(\w+)[`']?\s*\(",
    re.IGNORECASE,
)
col_re = re.compile(r"`(\w+)`\s+([^,\n]+)", re.IGNORECASE)
unquoted_col_re = re.compile(r"(?:^|,)\s*(\w+)\s+(INT|TINYINT|SMALLINT|MEDIUMINT|BIGINT|VARCHAR|CHAR|TEXT|FLOAT|DOUBLE|DATETIME|TIMESTAMP|BIT)\b", re.IGNORECASE)
like_re = re.compile(
    r"CREATE TABLE\s+(?:IF NOT EXISTS\s+)?[`']?(\w+)[`']?\s+LIKE\s+[`']?(\w+)[`']?",
    re.IGNORECASE,
)


def _body_after_open_paren(text: str, open_idx: int) -> str:
    depth = 1
    i = open_idx + 1
    while i < len(text) and depth:
        ch = text[i]
        if ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        i += 1
    return text[open_idx + 1 : i - 1]

CORE = {
    "tbcrealmd": {"account", "account_banned", "ip_banned", "realmlist", "realmcharacters", "uptime"},
    "tbccharacters": {
        "characters", "character_inventory", "item_instance", "character_spell",
        "character_queststatus", "character_aura", "character_action", "character_reputation",
        "character_skills", "character_social", "character_homebind", "character_pet",
        "guild", "guild_member", "guild_rank", "groups", "group_member",
        "mail", "mail_items", "auction", "instance", "character_instance",
        "corpse", "character_gifts", "character_spell_cooldown",
    },
    "tbcmangos": {
        "creature", "creature_template", "gameobject", "gameobject_template",
        "item_template", "quest_template", "npc_vendor", "npc_trainer", "npc_text",
        "gossip_menu", "gossip_menu_option",
        "creature_loot_template", "gameobject_loot_template", "item_loot_template",
        "reference_loot_template", "pickpocketing_loot_template", "skinning_loot_template",
        "fishing_loot_template", "disenchant_loot_template", "prospecting_loot_template",
        "instance_template", "areatrigger_teleport", "playercreateinfo",
        "playercreateinfo_item", "playercreateinfo_spell", "playercreateinfo_action",
        "playercreateinfo_skills", "spell_proc_event", "spell_chain", "spell_template",
        "creature_ai_scripts", "command", "game_event",
    },
    "tbclogs": {"logs_db_version", "logs_anticheat", "logs_spamdetect"},
}


def _parse_body(body: str):
    cols = []
    seen_cols = set()
    for cname, rest in col_re.findall(body):
        rest = rest.strip().rstrip(",")
        if cname.lower() in {"primary", "unique", "key", "constraint"}:
            continue
        seen_cols.add(cname.lower())
        cols.append((cname, rest.split()[0] if rest else "?"))
    if not cols:
        for cname, typ in unquoted_col_re.findall(body):
            if cname.lower() in {"primary", "unique", "key", "constraint", "create", "default"}:
                continue
            if cname.lower() not in seen_cols:
                cols.append((cname, typ))
    pk_inline = re.search(r"PRIMARY KEY\s+(?:NOT NULL\s+)?", body, re.I)
    pk = re.search(r"PRIMARY KEY\s*\(([^)]+)\)", body, re.I)
    pk_str = pk.group(1).replace("`", "").replace(" ", "") if pk else ""
    return cols, pk_str


def tables_in(path: Path):
    text = path.read_text(encoding="utf-8", errors="replace")
    out = []
    seen = set()
    for m in create_head_re.finditer(text):
        name = m.group(1)
        if name in seen:
            continue
        body = _body_after_open_paren(text, m.end() - 1)
        cols, pk = _parse_body(body)
        if not pk:
            id_pk = re.search(r"`id`[^,\n]*PRIMARY KEY", body, re.I)
            if id_pk:
                pk = "id"
        seen.add(name)
        out.append((name, cols, pk))
    for m in like_re.finditer(text):
        name, src = m.group(1), m.group(2)
        if name in seen:
            continue
        src_row = next((t for t in out if t[0] == src), None)
        cols = src_row[1] if src_row else []
        pk = src_row[2] if src_row else ""
        seen.add(name)
        out.append((name, cols, pk))
    return out

lines = [
    "# Generated from mangos-tbc/sql/base/{realmd,mangos,characters,logs}.sql",
    "# spec_depth: core = deep table doc in tables/; content = reuse tbc-db rows; catalog = schema only",
    "databases:",
]
for db, path in FILES.items():
    lines.append(f"  - name: {db}")
    lines.append(f"    source: mangos-tbc/sql/base/{path.name}")
    lines.append("    tables:")
    core = CORE.get(db, set())
    for name, cols, pk in tables_in(path):
        depth = "core" if name in core else ("content" if db == "tbcmangos" else "catalog")
        lines.append(f"      - name: {name}")
        lines.append(f"        pk: \"{pk}\"")
        lines.append(f"        spec_depth: {depth}")
        lines.append(f"        columns: {len(cols)}")

OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
print("wrote", OUT)
