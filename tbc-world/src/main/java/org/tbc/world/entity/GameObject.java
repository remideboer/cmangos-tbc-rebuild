package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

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
    /** Chest data3. Consumable nodes despawn when the loot window closes. */
    public boolean consumable;
    public int respawnDelayMs = 300_000;
    public long respawnAtMs;
    /** Players who already received one gather skill-up from this spawn. */
    public final java.util.Set<Long> gatherSkilled = new java.util.HashSet<>();
    /** gameobject_template data0 when type is SPELL_FOCUS (SpellFocusObject.dbc). */
    public int spellFocusId;
    /** gameobject_template data1 focus radius; 0 → interact range. */
    public int spellFocusDist;
    public final java.util.List<org.tbc.world.loot.LootSlot> lootItems = new java.util.ArrayList<>();

    public GameObject() {
        super(UpdateFields.GAMEOBJECT_END, TYPEID_GAMEOBJECT);
        setInt(UpdateFields.OBJECT_FIELD_TYPE, 0x21);
    }
}
