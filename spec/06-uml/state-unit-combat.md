# State — unit combat

```mermaid
stateDiagram-v2
    [*] --> AliveOOC: spawn or login

    AliveOOC --> AliveCombat: damage or swing or pulled
    AliveCombat --> AliveCombat: threat swings spells
    AliveCombat --> Evading: leash timeout or evade
    Evading --> AliveOOC: home reached reset
    AliveCombat --> Dead: health 0

    Dead --> Corpse: creature loot window
    Corpse --> [*]: despawn respawn timer
    Dead --> Ghost: player
    Ghost --> AliveOOC: resurrect or spirit healer

    AliveOOC --> Dead: instant kill
```

Creature-specific: Evading clears threat, heals, interrupts spells, `MotionMaster` home. Player-specific: no evade; combat flag drops after timer without hostiles (`PvpCombat` / rest flags separate).

Loot: corpse state includes `CREATURE_LOOT_STATUS_*` (none → looted → skin available → skinned).
