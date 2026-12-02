# Extract ScriptDevAI ScriptNames + CombatAI timers/spells into spec/05-domain/scripts/.
import re
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4] / "mangos-tbc" / "src" / "game" / "AI" / "ScriptDevAI" / "scripts"
OUT = Path(__file__).resolve().parent
OUT.mkdir(parents=True, exist_ok=True)

TBC_RAIDS = {
    "karazhan": ("eastern_kingdoms/karazhan", "Karazhan", 532),
    "gruuls_lair": ("outland/gruuls_lair", "Gruul's Lair", 565),
    "magtheridons_lair": ("outland/hellfire_citadel/magtheridons_lair", "Magtheridon's Lair", 544),
    "serpentshrine": ("outland/coilfang_reservoir/serpent_shrine", "Serpentshrine Cavern", 548),
    "the_eye": ("outland/tempest_keep/the_eye", "The Eye", 550),
    "hyjal": ("kalimdor/caverns_of_time/hyjal", "Hyjal Summit", 534),
    "black_temple": ("outland/black_temple", "Black Temple", 564),
    "sunwell": ("eastern_kingdoms/sunwell_plateau", "Sunwell Plateau", 580),
    "zulaman": ("eastern_kingdoms/zulaman", "Zul'Aman", 568),
}

TBC_DUNGEONS = {
    "hfc_ramparts": ("outland/hellfire_citadel/hellfire_ramparts", "Hellfire Ramparts", 543),
    "hfc_bf": ("outland/hellfire_citadel/blood_furnace", "Blood Furnace", 542),
    "hfc_sh": ("outland/hellfire_citadel/shattered_halls", "Shattered Halls", 540),
    "cf_slaves": ("outland/coilfang_reservoir/slave_pens", "Slave Pens", 547),
    "cf_underbog": ("outland/coilfang_reservoir/underbog", "Underbog", 546),
    "cf_steam": ("outland/coilfang_reservoir/steam_vault", "Steamvault", 545),
    "auch_mt": ("outland/auchindoun/mana_tombs", "Mana-Tombs", 557),
    "auch_ac": ("outland/auchindoun/auchenai_crypts", "Auchenai Crypts", 558),
    "auch_seth": ("outland/auchindoun/sethekk_halls", "Sethekk Halls", 556),
    "auch_sl": ("outland/auchindoun/shadow_labyrinth", "Shadow Labyrinth", 555),
    "tk_bot": ("outland/tempest_keep/botanica", "The Botanica", 553),
    "tk_mech": ("outland/tempest_keep/the_mechanar", "The Mechanar", 554),
    "tk_arc": ("outland/tempest_keep/arcatraz", "The Arcatraz", 552),
    "magisters": ("eastern_kingdoms/magisters_terrace", "Magisters' Terrace", 585),
    "cot_hillsbrad": ("kalimdor/caverns_of_time/old_hillsbrad", "Old Hillsbrad", 560),
    "cot_blackmorass": ("kalimdor/caverns_of_time/dark_portal", "Black Morass", 269),
}

CLASSIC_RAIDS = {
    "molten_core": ("eastern_kingdoms/molten_core", "Molten Core", 409),
    "blackwing_lair": ("eastern_kingdoms/blackwing_lair", "Blackwing Lair", 469),
    "aq20": ("kalimdor/ruins_of_ahnqiraj", "Ruins of Ahn'Qiraj", 509),
    "aq40": ("kalimdor/temple_of_ahnqiraj", "Temple of Ahn'Qiraj", 531),
    "naxxramas": ("eastern_kingdoms/naxxramas", "Naxxramas", 533),
    "zulgurub": ("eastern_kingdoms/zulgurub", "Zul'Gurub", 309),
    "onyxia": ("kalimdor/onyxias_lair", "Onyxia's Lair", 249),
}

spell_re = re.compile(r"^\s*(SPELL_\w+)\s*=\s*(\d+)", re.M)
name_re = re.compile(r'pNewScript->Name\s*=\s*"([^"]+)"')
action_re = re.compile(
    r"Add(?:Timerless)?CombatAction\(\s*(\w+)\s*,\s*([^;]+)\)"
)
npc_re = re.compile(r"^\s*(NPC_\w+|GO_\w+)\s*=\s*(\d+)", re.M)
type_re = re.compile(r"^\s*(TYPE_\w+)\s*=", re.M)


def extract_file(p: Path) -> dict:
    t = p.read_text(encoding="utf-8", errors="replace")
    return {
        "file": str(p.relative_to(ROOT)).replace("\\", "/"),
        "names": name_re.findall(t),
        "spells": spell_re.findall(t)[:40],
        "actions": action_re.findall(t)[:30],
        "ids": npc_re.findall(t)[:40],
        "types": type_re.findall(t)[:20],
        "sdname": re.search(r"SDName:\s*(.+)", t),
    }


def write_instance(key, rel, title, map_id, extra_note=""):
    folder = ROOT / rel.replace("/", "\\")
    if not folder.is_dir():
        print("MISSING", folder)
        return
    files = sorted(folder.glob("*.cpp")) + sorted(folder.glob("*.h"))
    chunks = []
    for f in files:
        if f.suffix not in {".cpp", ".h"}:
            continue
        d = extract_file(f)
        if not (d["names"] or d["spells"] or "boss_" in f.name or "instance" in f.name.lower()):
            continue
        chunks.append(d)

    lines = [
        f"# {title}",
        "",
        f"Map **{map_id}**. Source folder `scripts/{rel}`. Algorithms from C++ timers and spell ids — do not invent phases.",
        "",
        extra_note,
        "",
        "## Boss template fields",
        "",
        "Each boss: ScriptName, creature ids, encounter `TYPE_*` / doors, phases (HP% or timer → spell id + target), reset/wipe (`JustReachedHome` → FAIL), loot on DONE.",
        "",
    ]
    for d in chunks:
        lines.append(f"### `{d['file']}`")
        lines.append("")
        if d["sdname"]:
            lines.append(f"SDName: {d['sdname'].group(1).strip()}")
            lines.append("")
        if d["names"]:
            lines.append("ScriptNames: " + ", ".join(f"`{n}`" for n in d["names"]))
            lines.append("")
        if d["types"]:
            lines.append("Encounter bits: " + ", ".join(f"`{t}`" for t in d["types"][:15]))
            lines.append("")
        if d["ids"]:
            lines.append("| Token | Id |")
            lines.append("|-------|---:|")
            for k, v in d["ids"][:25]:
                lines.append(f"| `{k}` | {v} |")
            lines.append("")
        if d["spells"]:
            lines.append("| Spell token | Id |")
            lines.append("|-------------|---:|")
            for k, v in d["spells"]:
                lines.append(f"| `{k}` | {v} |")
            lines.append("")
        if d["actions"]:
            lines.append("| Action | Timer / flag |")
            lines.append("|--------|----------------|")
            for a, t in d["actions"]:
                lines.append(f"| `{a}` | `{t.strip()}` |")
            lines.append("")
        lines.append("Cast: `DoCastSpellIfCan` in `ExecuteAction`; target random player unless self (`nullptr`). Wipe: evade → instance FAIL. Reset: `CombatAI::Reset`.")
        lines.append("")

    outp = OUT / f"{key}.md"
    outp.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("wrote", outp.name, "files", len(chunks))


for k, (rel, title, mid) in {**TBC_RAIDS, **TBC_DUNGEONS, **CLASSIC_RAIDS}.items():
    write_instance(k, rel, title, mid)

# World / remaining: index only
world_names = []
for p in ROOT.rglob("*.cpp"):
    rel = p.relative_to(ROOT).as_posix()
    if any(rel.startswith(v[0]) for v in list(TBC_RAIDS.values()) + list(TBC_DUNGEONS.values()) + list(CLASSIC_RAIDS.values())):
        continue
    t = p.read_text(encoding="utf-8", errors="replace")
    for n in name_re.findall(t):
        world_names.append((n, rel))

world_names.sort()
wlines = [
    "# World and remaining ScriptDevAI",
    "",
    "Zone helpers, world bosses, and dungeons not covered by the raid/5-man instance files. **Name + purpose + key ids** — not full gossip trees.",
    "",
    "| ScriptName | File |",
    "|------------|------|",
]
for n, rel in world_names:
    wlines.append(f"| `{n}` | `{rel}` |")
(OUT / "world-remaining.md").write_text("\n".join(wlines) + "\n", encoding="utf-8")
print("world names", len(world_names))
