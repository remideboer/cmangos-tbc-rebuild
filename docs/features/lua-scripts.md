# Feature: NPC scripts in Lua, without a build

**Status:** first step built on 2026-12-27: the host, one test NPC and `.reload scripts`. Off by default. Not yet tested in
the client. Wish of Rémi of the same day: the server must be easy to extend with scripts, without a build.
**Code:** `ai/NpcEvents` (what happens to an NPC, in one place), `scripting` (the host), `scripting/lua` (the only package
that knows the engine). **Tests:** `NpcLuaScriptTest` (`TP-SL34-960` to `970`), `ArugalLuaTest`, client 6.440 to 6.444,
account `tester26`.

## Settings

- `Scripts.Enable` in `mangosd.conf`, default 0. With 0 no script is read, no engine starts and every NPC does what it did.
- `Scripts.Dir`, default `content/scripts`: every `*.lua` file below it, in the order of its path.
- `world.log` names at every load the files, the NPCs that listen to a script, and every script that replaces standard behaviour.

## What a script is

```lua
creature(13157, {                      -- creature_template entry, or a ScriptName such as "boss_arugal"
  on_aggro = function(self, enemy)
    self:yell("Fresh meat!")
    self:every(6000, 9000, function() return self:cast(self:victim(), 9532) end)
  end,
})
```

- A script **adds** to what the NPC already does. Only `replaces = true` switches the standard script (EventAI rows or the
  Java script of a ScriptName) off; walking, aggro on sight and white blows stay. Every replacement is in `world.log`.
- One NPC has at most one script. An entry goes before a ScriptName. The same key twice is a load error.
- Companions, pets and totems never run a script.
- A name without `local` stays inside its own file. `print` writes to `world.log`.

### Events

| Event | When |
|---|---|
| `on_aggro(self, enemy)` | the fight starts |
| `on_kill(self, victim)` | it killed a player or an NPC |
| `on_death(self, killer)` | it died; `self.data` is empty in its next life |
| `on_evade(self)` | it gives up and goes home |
| `on_emote(self, player, emote)` | a player makes a gesture at it, such as `TEXT_EMOTE.WAVE` |
| `on_spell_hit(self, caster, spell)` | a spell lands on it |

### What `self` can do

| Call | Meaning |
|---|---|
| `say(text)`, `yell(text [, sound])`, `emote(EMOTE.WAVE)` | what players near it see and hear |
| `cast(target, spell)` | with its own cast time, range and mana; `false` when it cannot now |
| `stop_casting()` | ends its cast bar |
| `victim()`, `random_enemy{except_top = true, players = true}` | whom it fights; `nil` when nobody fits |
| `after(ms, fn)`, `every(min, max, fn)` | timers of 100 ms and up; `fn` that returns `false` comes back after half a second |
| `cast_around(spell, yards)` | everyone it fights within that range; `false` when it cannot now |
| `fight_from(yards, {spells})` | in a fight, from `on_aggro`: it stays at that distance as long as one of these spells works, and walks up to its victim when it is silenced or out of mana |
| `in_combat()`, `distance(unit)`, `in_melee(unit)` | |
| `data` | a table of this one NPC |

`self` and every other unit have `name()`, `level()`, `health_pct()`, `alive()` and `is_player()`. A unit that left the map
answers `nil`. Timers stop when the NPC dies or goes home, and wait while it is stunned or flees.

## Safety

- A script cannot reach files, the network, the database or Java.
- One call may take 100,000 steps of Lua and 200 ms, so an endless loop stops and the world goes on.
- An error stays with its script. `world.log` has the file and the line. After three errors the script is off until the next
  reload, and its NPCs have their standard behaviour back.
- An event that a script causes itself (its spell kills someone) runs after the current one, 32 deep at most.

## Reload

`.reload scripts` is for administrators and the test accounts. It is all or nothing: with an error in any file the old scripts
stay, and the chat names the file and the line. After a reload `self.data` is empty, timers are gone, and an NPC in a fight
gets `on_aggro` again.

## Engine

Luava 0.3.0 (Lua 5.4, Java, MPL 2.0) behind `ScriptEngine`. The host and its API do not name an engine: Typhon can come
behind the same interface later (backlog O-3).

## Trial: a boss of the game

`content/script-trials/arugal.lua` is Archmage Arugal in Lua, next to the Java version `ArugalAI` that stays the standard. The
server does not read that directory: copy the file to `content/scripts` and type `.reload scripts` to play it, remove the
copy and reload to go back. `ArugalLuaTest` runs every test of the dungeon with it. The trial decides whether bosses can be
written in Lua; it asked for `fight_from`, `cast_around` and `in_melee`.

Measured on 2026-12-27 in the test world, 120 fights of ten minutes each: per fight 142 to 143 Void Bolts, 20 to 21 Curses
and 17 to 18 jumps in both versions. A whole world tick took 7 to 9 µs with either, of the 50 ms there are.

## Test NPC

`content/scripts/makasgar.lua`: Makasgar (13157), a level 12 troll alone on an islet off the coast of Durotar, without a script of his own. He
answers a wave, and in a fight he shouts and casts Lightning Bolt.
