# Bosses in Lua

One `.lua` file per boss, in a directory per dungeon, such as `scarlet_monastery/herod.lua`. The world reads them at every
start, also with `Scripts.Enable = 0`, and again on `.reload scripts`. No build is needed.

- New bosses go here. Bosses that already have a Java script (`instance`, `script`) stay Java.
- The key is the `ScriptName` of the boss. Doors, chests and scenes of the dungeon stay in its Java `InstanceScript`; the
  two talk through `signal_dungeon` and `on_signal`.
- To change a boss for yourself, put a script with the same key in `content/scripts` instead: that one wins.
- What a script can do: `docs/features/lua-scripts.md`. Every boss has a page in `spec/05-domain/scripts/` and a JUnit.
