# Spell effect and aura algorithms

Every `SpellEffects` **0–153** and `AuraType` **0–261**. Dispatch tables: `SpellEffects.cpp` `pEffect`, `SpellAuras.cpp` `AuraHandler`. **Not** a port of those bodies. Params: `damage` = `EffectBasePoints[i]+1` (signed); `misc` = `EffectMiscValue[i]`; target = resolved unit/GO/item. Dummy / SCRIPT_EFFECT / OVERRIDE_CLASS_SCRIPTS: plugin (slice 34). Unused handlers mutate nothing.

Ids: [spell-effects-catalog.md](spell-effects-catalog.md), [spell-auras-catalog.md](spell-auras-catalog.md). Pipeline: [spells-and-auras.md](spells-and-auras.md).

## Effects 0–153

| Id | Mutates |
|---:|---------|
| 0 | No-op (`EffectNULL`). |
| 1 | Kill living `unitTarget` (self: skip interrupt). |
| 2 | School damage: bonuses, miss table, `DealDamage`, combat log. |
| 3 | Dummy: plugin by spell id. |
| 4–5 | 4 unused. 5 teleport unit to dest / caster / grave / spell_target_position. |
| 6 | Apply aura `EffectApplyAuraName` (duration DBC). |
| 7 | Environmental damage (fire/lava/fall type in misc). |
| 8 | Drain power type `misc`; damage amount. |
| 9 | Health leech: damage target, heal caster. |
| 10 | Heal: bonuses, crit 1.5×, log. |
| 11 | Bind hearth (`character_homebind`) at current loc. |
| 12–15 | Unused portal/ritual. |
| 16 | Complete quest `misc` for player. |
| 17 | Weapon damage, no school (physical line). |
| 18 | Resurrect request (`SMSG_RESURRECT_REQUEST`); HP from damage. |
| 19 | Extra melee swings (`m_extraAttacks`). |
| 20–21 | Empty markers (Dodge/Evade DND). |
| 22–23 | Enable parry / block (empty apply; client). |
| 24 | Create item `ItemType` × count from damage. |
| 25–26 | Empty weapon/defense usability markers. |
| 27 | Persistent area aura (dynobject). |
| 28 | Summon by `SummonProperties` (`misc`). |
| 29 | Leap forward to dest. |
| 30 | Energize power `misc`. |
| 31 | Weapon percent damage. |
| 32 | Trigger missile spell at dest. |
| 33 | Open lock (skill vs Lock.dbc) on GO/item. |
| 34 | Transform item into another (change item). |
| 35 | Party area aura. |
| 36 | Learn spell `TriggerSpell` / misc. |
| 37 | Empty SPELLDEFENSE marker. |
| 38 | Dispel `misc` dispel type, `damage` max. |
| 39 | Empty; misc = language id. |
| 40 | Dual wield skill flag. |
| 41–42 | Unused old summons. |
| 43 | Teleport units to face caster. |
| 44 | Skill step (`misc` skill, damage = value). |
| 45 | Add honor points (`damage`). |
| 46 | Spawn animation / dynflags on unit. |
| 47 | Trade skill (profession cast). |
| 48–49 | Unused stealth/detect. |
| 50 | Summon transmitted GO (portals). |
| 51–52 | Unused crit/hit force. |
| 53 | Permanent enchant on item (`misc` enchant). |
| 54 | Temporary enchant; duration from damage s (else 3600). |
| 55 | Tame creature → hunter pet. |
| 56 | Summon pet (warlock/hunter current). |
| 57 | Pet learns spell. |
| 58 | Weapon damage. |
| 59 | Open lock with item (same as 33). |
| 60 | Proficiency (weapon/armor skill). |
| 61 | Send event `misc` (dbscript / GO). |
| 62 | Power burn (damage as mana burn + HP). |
| 63 | Add threat `damage`. |
| 64 | Trigger spell (no GCD). |
| 65–66 | Unused funnels. |
| 67 | Heal to max health. |
| 68 | Interrupt current cast of school `misc`. |
| 69 | Distract facing `damage` ms. |
| 70 | Pull (Distract Move); unused-like. |
| 71 | Pickpocket loot. |
| 72 | Add farsight camera (dynobject). |
| 73–74 | Unused old possess/totem. |
| 75 | Heal mechanical (one spell). |
| 76 | Summon wild object (no slot). |
| 77 | Script effect: plugin. |
| 78 | Unused ATTACK. |
| 79 | Sanctuary: drop combat, PvP delay. |
| 80 | Add combo points `damage`. |
| 81 | Unused create house. |
| 82 | Bind sight (no-op NULL). |
| 83 | Duel: spawn arbiter GO, `SMSG_DUEL_REQUESTED`. |
| 84 | Unstuck teleport. |
| 85 | Ritual summon player. |
| 86 | Activate GO (use / custom anim). |
| 87–91 | Unused old totem slots / threat-all. |
| 92 | Temp enchant on **mainhand**. |
| 93 | Unused phantasm. |
| 94 | Self-resurrect (soulstone). |
| 95 | Skinning loot on corpse. |
| 96 | Charge to target. |
| 97 | Unused critter. |
| 98 | Knock back (horiz/vert from misc/damage). |
| 99 | Disenchant loot. |
| 100 | Inebriate (drunk value). |
| 101 | Feed pet (happiness from item). |
| 102 | Dismiss pet. |
| 103 | Reputation `misc` faction, `damage` amount. |
| 104–107 | Summon object in slots 1–4. |
| 108 | Dispel mechanic `misc`. |
| 109 | Resummon dead hunter pet. |
| 110 | Unsummon all totems. |
| 111 | Durability damage flat. |
| 112 | Unused old demon. |
| 113 | Resurrect (new; same as 18 with extra). |
| 114 | Taunt (attack me). |
| 115 | Durability damage percent. |
| 116 | Skin player corpse (BG insignia). |
| 117 | Spirit heal (BG). |
| 118 | Skill (profession value). |
| 119 | Pet area aura. |
| 120 | Teleport to graveyard (test). |
| 121 | Normalized weapon damage. |
| 122 | Unused. |
| 123 | Send taxi path `misc`. |
| 124 | Pull towards caster. |
| 125 | Modify threat percent. |
| 126 | Spellsteal beneficial buffs. |
| 127 | Prospecting loot. |
| 128–129 | Friend / enemy area aura. |
| 130 | Redirect threat to caster. |
| 131 | Play sound `misc` (`SoundEntries`). |
| 132 | Play music `misc`. |
| 133 | Unlearn profession spec. |
| 134 | Kill credit group (`misc` entry). |
| 135 | Call pet (NULL). |
| 136 | Heal percent of max. |
| 137 | Energize percent. |
| 138 | Leap back. |
| 139 | Unused clear quest. |
| 140–141 | Force target to cast (with value on 141). |
| 142 | Trigger spell with value. |
| 143 | Owner area aura. |
| 144 | Knockback from position. |
| 145 | Pull towards dest. |
| 146 | Unused. |
| 147 | Fail quest `misc`. |
| 148 | Unused. |
| 149 | Charge to dest. |
| 150 | Unused. |
| 151 | Trigger ritual of summoning. |
| 152 | Summon RAF friend. |
| 153 | Create tamed pet (`misc` entry). |

## Auras 0–261

Apply/unapply unless noted. Periodic types tick on `Amplitude`. `NoImmediateEffect` = modifier read in the named function, not in `Handle`.

| Id | Mutates |
|---:|---------|
| 0 | None. |
| 1 | Bind sight camera to target. |
| 2 | Possess: take control, pet bar. |
| 3 | Periodic school damage. |
| 4 | Dummy aura: plugin. |
| 5–7 | Confuse / charm / fear unit state. |
| 8 | Periodic heal. |
| 9 | Mod melee/ranged attack speed %. |
| 10 | Mod threat % by school mask. |
| 11 | Taunt (force victim). |
| 12 | Stun. |
| 13 | Mod damage done (school). |
| 14 | Mod damage taken (Melee/Spell bonus taken). |
| 15 | Damage shield on melee hit. |
| 16–17 | Stealth / stealth detect. |
| 18–19 | Invis / invis detect. |
| 20–21 | Obs % health / mana regen. |
| 22 | Mod resistance. |
| 23 | Periodic trigger spell. |
| 24 | Periodic energize. |
| 25 | Pacify (can't attack). |
| 26 | Root. |
| 27 | Silence. |
| 28 | Reflect spells (`SpellHitResult`). |
| 29 | Mod stat (misc = stat). |
| 30 | Mod skill. |
| 31–33 | Increase / mounted / decrease speed. |
| 34–35 | Increase health / energy. |
| 36 | Shapeshift form `misc`. |
| 37–41 | Effect / state / school / damage / dispel immunity. |
| 42–43 | Proc trigger spell / damage. |
| 44–45 | Track creatures / resources. |
| 46 | Unused. |
| 47 | Mod parry %. |
| 48 | Unused. |
| 49 | Mod dodge %. |
| 50 | Unused block skill. |
| 51–52 | Mod block % / crit %. |
| 53 | Periodic leech. |
| 54–55 | Mod hit / spell hit chance. |
| 56 | Transform display `misc`. |
| 57 | Mod spell crit %. |
| 58 | Increase swim speed. |
| 59 | Mod damage done vs creature type. |
| 60 | Pacify + silence. |
| 61 | Mod scale %. |
| 62 | Periodic health funnel. |
| 63 | Unused mana funnel. |
| 64 | Periodic mana leech. |
| 65 | Mod casting speed (no stack). |
| 66 | Feign death. |
| 67 | Disarm. |
| 68 | Stalked (hunter mark visual). |
| 69 | School absorb. |
| 70 | Unused extra attacks visual. |
| 71 | Spell crit % by school. |
| 72–73 | Mod power cost % / flat by school. |
| 74 | Reflect spells school. |
| 75 | Mod language (chat). |
| 76 | Far sight. |
| 77 | Mechanic immunity. |
| 78 | Mounted: display + speeds. |
| 79 | Mod damage % done. |
| 80 | Mod % stat. |
| 81 | Split damage %. |
| 82 | Water breathing. |
| 83 | Mod base resistance. |
| 84–85 | Mod health / power regen. |
| 86 | Channel death item (create on death). |
| 87 | Mod damage % taken. |
| 88 | Mod health regen %. |
| 89 | Periodic damage %. |
| 90 | Unused resist chance. |
| 91 | Mod detect range. |
| 92 | Prevent fleeing. |
| 93 | Unattackable. |
| 94 | Interrupt regen. |
| 95 | Ghost (8326). |
| 96 | Spell magnet. |
| 97 | Mana shield absorb. |
| 98 | Mod skill (talent). |
| 99 | Mod attack power. |
| 100 | Unused auras visible. |
| 101 | Mod resistance %. |
| 102 | Mod melee AP vs creature. |
| 103 | Mod total threat. |
| 104–106 | Water walk / feather fall / hover (force ACK packets). |
| 107–108 | Add flat / pct spellmod. |
| 109 | Add target trigger. |
| 110 | Power regen %. |
| 111 | Caster hit trigger (magnet). |
| 112 | Override class scripts: plugin. |
| 113–114 | Ranged damage taken flat / %. |
| 115 | Mod healing taken. |
| 116 | Regen during combat. |
| 117 | Mechanic resistance. |
| 118 | Healing taken %. |
| 119 | Unused share pet tracking. |
| 120 | Untrackable. |
| 121 | Empathy. |
| 122 | Offhand damage %. |
| 123 | Mod target resistance. |
| 124 | Mod ranged AP. |
| 125–126 | Melee damage taken / %. |
| 127 | Ranged AP attacker bonus. |
| 128 | Possess pet. |
| 129–130 | Speed / mounted speed always. |
| 131 | Ranged AP vs creature. |
| 132–133 | Energy / health %. |
| 134 | Mana regen interrupt. |
| 135–136 | Healing done / %. |
| 137 | Total stat %. |
| 138 | Melee haste. |
| 139 | Force reaction (reputation standing). |
| 140–141 | Ranged haste / ammo haste. |
| 142–143 | Base resistance % / exclusive. |
| 144 | Safe fall. |
| 145–146 | Unused charisma/persuaded. |
| 147 | Mechanic immunity mask. |
| 148 | Retain combo points. |
| 149 | Resist pushback. |
| 150 | Shield block value %. |
| 151 | Track stealthed. |
| 152 | Mod detected range. |
| 153 | Split damage flat. |
| 154–155 | Stealth level / water breathing extra. |
| 156 | Reputation gain %. |
| 157 | Unused pet damage multi. |
| 158 | Shield block value flat. |
| 159 | No PvP credit (`RewardHonor`). |
| 160 | AoE avoidance. |
| 161 | Health regen in combat. |
| 162 | Power burn mana periodic. |
| 163 | Crit damage bonus. |
| 164–165 | Unused. |
| 166–167 | AP % / ranged AP %. |
| 168–169 | Damage done / crit % versus. |
| 170 | Detect Amore. |
| 171–172 | Speed / mounted not stacking. |
| 173 | Unused champion spells. |
| 174–175 | Spell dmg / healing of stat %. |
| 176 | Spirit of Redemption (die at end). |
| 177 | AoE charm. |
| 178 | Debuff resistance. |
| 179 | Attacker spell crit chance. |
| 180 | Flat spell damage versus. |
| 181 | Unused. |
| 182 | Resistance of stat %. |
| 183 | Critical threat. |
| 184–188 | Attacker melee/ranged/spell hit/crit chances. |
| 189 | Mod combat rating. |
| 190 | Faction reputation gain. |
| 191 | Use normal movement speed. |
| 192–193 | Melee+ranged haste / haste all. |
| 194–195 | Deprecated. |
| 196 | Mod cooldown (NULL). |
| 197 | Attacker spell+weapon crit. |
| 198 | Unused all weapon skills. |
| 199 | Increase spell hit %. |
| 200 | XP %. |
| 201 | Fly (`SetCanFly`). |
| 202 | Ignore combat result. |
| 203–205 | Attacker melee/ranged/spell crit damage. |
| 206–211 | Flight speed variants (stacking / mounted / not stack). |
| 212 | Ranged AP of stat %. |
| 213 | Rage from damage dealt. |
| 214 | Tamed pet passive (NULL). |
| 215 | Arena preparation. |
| 216 | Spell haste. |
| 217 | Unused. |
| 218 | Ranged haste. |
| 219 | Mana regen from stat. |
| 220 | Unused rating from stat. |
| 221 | Detaunt. |
| 222 | Unused. |
| 223 | Cold Stare (NULL). |
| 224 | Unused. |
| 225 | Prayer of Mending (raid proc from charge). |
| 226 | Periodic dummy. |
| 227 | Periodic trigger spell with value. |
| 228 | Detect stealth. |
| 229 | AoE damage avoidance. |
| 230 | Increase max health (Commanding Shout). |
| 231 | Proc trigger spell with value. |
| 232 | Mechanic duration mod. |
| 233 | Set model to creature `misc` (NULL handler). |
| 234 | Mechanic duration mod not stack. |
| 235 | Dispel resist. |
| 236 | Unused. |
| 237–238 | Spell dmg / healing of AP. |
| 239 | Scale 2 (Noggenfogger). |
| 240 | Expertise. |
| 241 | Force move forward. |
| 242 | Unused. |
| 243 | Faction override. |
| 244 | Comprehend language. |
| 245–246 | Unused. |
| 247 | Mirror image (clone caster). |
| 248 | Mod combat result chance (dodge/parry/block). |
| 249 | NULL. |
| 250 | Increase health 2. |
| 251 | Mod enemy dodge (NULL). |
| 252–260 | Unused. |
| 261 | Phase (`misc` phase mask). |

## Leftover player packets

GUIDs **raw** unless noted. See [spell.md](../03-protocol/packets/spell.md) leftover section.

## Source

`SpellEffects.cpp` `pEffect[0..153]`, `SpellAuras.cpp` `AuraHandler[0..261]`.
