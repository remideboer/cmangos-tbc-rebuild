# One-shot extractor: Chat.cpp command tables → gm-commands.md body.
# Skip anticheat / ahbot / playerbot (vision-Out).
import re
from pathlib import Path

src = Path(__file__).resolve().parents[3] / "mangos-tbc" / "src" / "game" / "Chat" / "Chat.cpp"
text = src.read_text(encoding="utf-8", errors="replace")

# Strip Out groups' ifdef blocks and anticheat table usage later by name.
SKIP_ROOT = {"anticheat", "ahbot", "rndbot", "bot", "pmon"}

# Remove ENABLE_PLAYERBOTS / BUILD_AHBOT / BUILD_DEPRECATED_PLAYERBOT blocks (non-greedy per ifdef).
for pat in (
    r"#ifdef ENABLE_PLAYERBOTS.*?#endif",
    r"#ifdef BUILD_AHBOT.*?#endif",
    r"#ifdef BUILD_DEPRECATED_PLAYERBOT.*?#endif",
    r"#ifndef BUILD_AHBOT.*?#endif",
):
    text = re.sub(pat, "", text, flags=re.S)

entry_re = re.compile(
    r'\{\s*"([^"]+)"\s*,\s*(SEC_\w+)\s*,\s*(true|false)\s*,\s*'
    r'(?:&ChatHandler::(\w+)|nullptr)\s*,\s*"[^"]*"\s*,\s*(\w+|nullptr)\s*\}'
)

tables = {}
for m in re.finditer(
    r"static ChatCommand (\w+)\s*\[\s*\]\s*=\s*\{(.*?)\n\s*\};",
    text,
    re.S,
):
    name, body = m.group(1), m.group(2)
    rows = []
    for e in entry_re.finditer(body):
        cmd, sec, cons, handler, child = e.groups()
        if cmd is None:
            continue
        rows.append(
            {
                "name": cmd,
                "sec": sec,
                "console": cons == "true",
                "handler": handler,
                "child": None if child == "nullptr" else child,
            }
        )
    tables[name] = rows

SKIP_CHILD_TABLES = {"anticheatCommandTable", "ahbotCommandTable"}


def handle_to_effect(h: str) -> str:
    if not h:
        return "subcommands"
    n = h
    if n.startswith("Handle"):
        n = n[6:]
    if n.endswith("Command"):
        n = n[:-7]
    # CamelCase → words
    words = re.sub(r"([A-Z])", r" \1", n).strip()
    return f"{words} (see `{h}`)."


def walk(table_name: str, prefix: str, out: list, depth=0):
    if table_name in SKIP_CHILD_TABLES:
        return
    for row in tables.get(table_name, []):
        if not prefix and row["name"] in SKIP_ROOT:
            continue
        path = f"{prefix} {row['name']}".strip() if prefix else row["name"]
        if row["child"]:
            walk(row["child"], path, out, depth + 1)
        else:
            out.append(
                {
                    "path": path,
                    "sec": row["sec"],
                    "console": row["console"],
                    "handler": row["handler"] or "",
                    "effect": handle_to_effect(row["handler"] or ""),
                }
            )


leaves = []
walk("commandTable", "", leaves)
leaves.sort(key=lambda x: x["path"])

lines = []
lines.append("# GM command encyclopedia")
lines.append("")
lines.append(
    "Invokable `.` / `!` commands from `Chat.cpp` `getCommandTable`. "
    "SQL `command` (world DB) overlays **security** and **help** by name (`SetDataForCommandInTable`). "
    "C++ tree is source of truth for handlers. Skip **anticheat** and **ahbot** / playerbot groups (vision-Out)."
)
lines.append("")
lines.append("Prefix: `.` or `!` (same parser). `PlayerCommands` may expose a subset to `SEC_PLAYER`. `GM.LowerSecurity` blocks targeting equal/higher security.")
lines.append("")
lines.append("| Value | Name |")
lines.append("|------:|------|")
lines.append("| 0 | `SEC_PLAYER` |")
lines.append("| 1 | `SEC_MODERATOR` |")
lines.append("| 2 | `SEC_GAMEMASTER` |")
lines.append("| 3 | `SEC_ADMINISTRATOR` |")
lines.append("| 4 | `SEC_CONSOLE` (mangosd console only) |")
lines.append("")
lines.append("Args: selected target (or name/guid in args) unless the handler is console-only. Exact syntax: SQL `command.help` when present, else `Handle*` in `Level0.cpp` / `Level1.cpp` / `Level2.cpp` / `Level3.cpp` / `debugcmds.cpp` / `TicketCommands.cpp`.")
lines.append("")
lines.append(f"Leaf count in this dump: **{len(leaves)}** (nested names like `reload all`).")
lines.append("")
lines.append("| Command | Default `SEC_*` | Console | `Handle*` | Effect |")
lines.append("|---------|-----------------|:-------:|-----------|--------|")
for L in leaves:
    cons = "yes" if L["console"] else "no"
    h = L["handler"] if L["handler"] else "—"
    lines.append(
        f"| `{L['path']}` | `{L['sec']}` | {cons} | `{h}` | {L['effect']} |"
    )
lines.append("")
lines.append("## Groups (top-level)")
lines.append("")
lines.append(
    "reload, debug, spawn (`npc`/`gobject`/`go`), modify, lookup, tele, ban/unban, ticket, account, learn, gm, character, reset, send, server, honor, quest, instance, guild, pet, wp, mmap, list, pool, event, titles, trigger, channel, cast, pdump, auction (GM, not AH-bot internals), arena, loot, movement, combat, testing, bg."
)
lines.append("")
lines.append("## Source")
lines.append("")
lines.append("- `mangos-tbc/src/game/Chat/Chat.cpp` (`getCommandTable`)")
lines.append("- `mangos-tbc/src/game/Chat/Level0.cpp` … `Level3.cpp`, `debugcmds.cpp`, `TicketCommands.cpp`")
lines.append("- World SQL `command` overlay")
lines.append("")

out = Path(__file__).with_name("gm-commands.md")
out.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"wrote {out} leaves={len(leaves)}")
