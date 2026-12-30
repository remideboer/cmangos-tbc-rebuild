package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * An object in the world that does not live but can be used: a door, a chest, a vein, a trap, a boat. It holds its
 * state, its loot and the time at which it comes back.
 *
 * <p>Changes when: an object has to remember something new. What happens on use is up to {@code GameObjectUse}.
 * <p>Works with: {@code GameObjectSpawner} (places it), {@code Gathering} and {@code Locks} (who may open it).
 */
public final class GameObject extends Entity {
    public static final int TYPEID_GAMEOBJECT = 5;
    /** SharedDefines.h GAMEOBJECT_TYPE_QUESTGIVER. */
    public static final int TYPE_QUESTGIVER = 2;
    public int entry;
    public int type;
    public int displayId;
    public String name = "";
    public String scriptName = "";
    public int state = 1;
    public float size = 1f;
    public int flags;
    public int faction;
    /** gameobject.rotation0–3. Both of the last pair at 0 means “derive from facing”. */
    public float rot0;
    public float rot1;
    public float rot2;
    public float rot3 = 1f;
    /** MO transport path progress ms (movement.md); period from DB when loaded. */
    public int pathProgress;
    public int periodMs;
    /** Chest / interactable loot (FillLoot for gameobject_loot_template). */
    public int lootGold;
    public boolean lootable;
    /** False after a gather until {@link #respawnAtMs}. */
    public boolean spawned = true;
    /** gameobject_template data1 for a chest. */
    public int lootId;
    /** Chest data3. Consumable nodes despawn once they are empty. */
    public boolean consumable;
    /** Chest data4 and data5: how often a vein can be mined before it is gone. */
    public int minOpens;
    public int maxOpens;
    public int opens;
    /** Chest data2: how long a chest that stays needs before it holds something again. */
    public int restockMs;
    public long restockAtMs;
    /** What is in it has been rolled, and waits for whoever opens it next. */
    public boolean filled;
    /** When a chest that was left with something in it goes; 0 is not opened yet. */
    public long abandonedAtMs;
    public int respawnDelayMs = 300_000;
    public long respawnAtMs;
    /** Players who already received one gather skill-up from this spawn. */
    public final java.util.Set<Long> gatherSkilled = new java.util.HashSet<>();
    /** gameobject_template data0 when type is SPELL_FOCUS (SpellFocusObject.dbc). */
    public int spellFocusId;
    /** gameobject_template data1 focus radius; 0 → interact range. */
    public int spellFocusDist;
    public final java.util.List<org.tbc.world.loot.LootSlot> lootItems = new java.util.ArrayList<>();

    /** Who used it last, for the trap that goes with it; WorldTraps sets it back to 0. */
    public long touchedBy;
    /** The trap of a player, which Traps looks after. */
    public boolean ownTrap;

    public GameObject() {
        super(UpdateFields.GAMEOBJECT_END, TYPEID_GAMEOBJECT);
        setInt(UpdateFields.OBJECT_FIELD_TYPE, 0x21);
    }
}
