# Extract RegisterSpellScript + leading // spell-id comments → class-spell-scripts.md
import re
from pathlib import Path

DIR = Path(__file__).resolve().parents[3] / "mangos-tbc" / "src" / "game" / "Spells" / "Scripts" / "Scripting" / "ClassScripts"
OUT = Path(__file__).resolve().with_name("class-spell-scripts.md")

reg = re.compile(r'RegisterSpellScript<(\w+)>\("([^"]+)"\)')
comment_ids = re.compile(r"^//\s*([\d, \-]+)\s*-\s*(.+)$", re.M)

lines = [
    "# Class spell scripts",
    "",
    "Plugin scripts under `Spells/Scripts/Scripting/ClassScripts/` (9 classes + `ScalingAuras.cpp`). Each row: script key → C++ struct → hooks. Algorithms, not C++ copies. Bind via `spell_script_target` / `RegisterSpellScript` name matching `spell_template` script name or hardcoded Register.",
    "",
    "Battleground flag-click scripts live in `battlegrounds.cpp` (WSG 23383/23384 pickup) — see [battleground.md](../03-protocol/packets/battleground.md).",
    "",
]

for cpp in sorted(DIR.glob("*.cpp")):
    t = cpp.read_text(encoding="utf-8", errors="replace")
    lines.append(f"## {cpp.stem}")
    lines.append("")
    lines.append(f"Source: `ClassScripts/{cpp.name}`.")
    lines.append("")
    # Map struct → nearby comment
    structs = {}
    for m in re.finditer(r"//\s*([\d, ]+)\s*-\s*([^\n]+)\nstruct (\w+)", t):
        structs[m.group(3)] = (m.group(1).strip(), m.group(2).strip())
    regs = reg.findall(t)
    if not regs:
        lines.append("(no RegisterSpellScript in this file)")
        lines.append("")
        continue
    lines.append("| Spell id(s) | Script key | Struct | Hooks (file) |")
    lines.append("|-------------|------------|--------|----------------|")
    for struct, key in regs:
        ids, title = structs.get(struct, ("", struct))
        hooks = []
        block = re.search(rf"struct {struct}[\s\S]*?\n\}};", t)
        if block:
            b = block.group(0)
            for h in (
                "OnCheckTarget",
                "OnCast",
                "OnHit",
                "OnEffectExecute",
                "OnAuraInit",
                "OnApply",
                "OnRemove",
                "OnPeriodicTick",
                "OnAbsorb",
            ):
                if h in b:
                    hooks.append(h)
        lines.append(
            f"| {ids or '—'} | `{key}` | `{struct}` | {', '.join(hooks) or 'see cpp'} |"
        )
    lines.append("")

lines.append("## Behavior notes")
lines.append("")
lines.append("- Warrior Execute (5308) casts 20647 with rage-scaled BP then zeros rage on hit.")
lines.append("- Warlock Unstable Affliction dispel → 31117 silence on dispeller.")
lines.append("- Paladin / Priest / Mage / Hunter / Rogue / Druid / Shaman: same Register table; implement hook bodies from the named struct (one function each).")
lines.append("- ScalingAuras: coeff/AP scaling auras used by several classes.")
lines.append("")
lines.append("## Source")
lines.append("")
lines.append("`mangos-tbc/src/game/Spells/Scripts/Scripting/ClassScripts/`")
lines.append("")
OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
print("wrote", OUT, "classes", len(list(DIR.glob('*.cpp'))))
