# Sequence — spell cast

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant S as Session
    participant P as Player caster
    participant Sp as Spell
    participant T as Unit target
    participant Ob as Nearby observers

    C->>S: CMSG_CAST_SPELL spellId castCount targets
    S->>P: HandleCastSpell
    P->>Sp: new Spell Prepare
    Sp->>Sp: Check range power GCD cooldown
    alt fail
        Sp-->>C: SMSG_CAST_RESULT
    else ok
        Sp-->>C: SMSG_SPELL_START
        Sp-->>Ob: SMSG_SPELL_START
        Note over Sp: wait cast time unless instant
        Sp->>P: spend power
        Sp-->>C: SMSG_SPELL_GO
        Sp-->>Ob: SMSG_SPELL_GO
        Sp->>T: effect e.g. school damage
        T->>T: health field dirty threat
        T-->>C: combat log and values update
        T-->>Ob: same if in range
        Sp->>P: cooldown GCD
    end
```

Auras: after Go, target gains an Aura; ticks send `SMSG_PERIODICAURALOG` and health updates. Channelled spells stay in `Spell` until cancel or finish.
