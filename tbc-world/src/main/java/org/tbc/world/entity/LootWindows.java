package org.tbc.world.entity;

/**
 * What a character has last opened to loot, for each way to do so: skinning, pickpocketing, disenchanting and the like.
 *
 * <p>Changes when: there is another way to open loot.
 */
public final class LootWindows {
    private long lastSkinningLootGuid;
    private long lastInsigniaLootGuid;
    private int lastSkinnedRepop;
    private long lastPickpocketLootGuid;
    private long lastDisenchantLootGuid;
    private long lastProspectingLootGuid;
    private long lastOpenLockLootGuid;

    /**
     * CMaNGOS Loot::ShowContentTo after EffectSkinning — SMSG_LOOT_RESPONSE pickpocketing.
     */
    public void showSkinningLoot(long guid) {
        lastSkinningLootGuid = guid;
    }

    public long lastSkinningLootGuid() {
        return lastSkinningLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after RemovedInsignia — SMSG_LOOT_RESPONSE corpse.
     */
    public void showInsigniaLoot(long guid) {
        lastInsigniaLootGuid = guid;
    }

    public long lastInsigniaLootGuid() {
        return lastInsigniaLootGuid;
    }

    /** CMaNGOS SMSG_PLAYER_SKINNED uint8 — 1 when death timer forced repop. */
    public void setLastSkinnedRepop(int repop) {
        lastSkinnedRepop = repop;
    }

    public int lastSkinnedRepop() {
        return lastSkinnedRepop;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectPickPocket — SMSG_LOOT_RESPONSE pickpocketing.
     */
    public void showPickpocketLoot(long guid) {
        lastPickpocketLootGuid = guid;
    }

    public long lastPickpocketLootGuid() {
        return lastPickpocketLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectDisEnchant — item loot pickpocketing.
     */
    public void showDisenchantLoot(long guid) {
        lastDisenchantLootGuid = guid;
    }

    public long lastDisenchantLootGuid() {
        return lastDisenchantLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectProspecting — item loot pickpocketing.
     */
    public void showProspectingLoot(long guid) {
        lastProspectingLootGuid = guid;
    }

    public long lastProspectingLootGuid() {
        return lastProspectingLootGuid;
    }

    /**
     * CMaNGOS SendLoot after EffectOpenLock — item loot pickpocketing.
     */
    public void showOpenLockLoot(long guid) {
        lastOpenLockLootGuid = guid;
    }

    public long lastOpenLockLootGuid() {
        return lastOpenLockLootGuid;
    }
}
