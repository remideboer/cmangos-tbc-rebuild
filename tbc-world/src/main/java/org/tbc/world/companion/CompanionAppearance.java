package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.catalog.ItemCatalog;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.WorldSession;

/**
 * Makes the body of a companion look like its character, gear included. The client asks for that as for a Mirror Image
 * (CMaNGOS HandleAuraMirrorImage, HandleGetMirrorimageData).
 *
 * <p>Changes when: the client has to show something else of the character.
 * <p>Works with: {@link CompanionService} and {@link CompanionSheet} (call it at the summons and at new gear),
 * {@code InteractionHandler} (answers the question of the client), {@link ItemTemplate} (the look of an item).
 */
public final class CompanionAppearance {
    /** Unit.h UNIT_FLAG2_CLONED — client expects this on player-model clones. */
    public static final int UNIT_FLAG2_CLONED = 0x10;

    /** SharedDefines equipment slots used by SMSG_MIRRORIMAGE_DATA gear block. */
    private static final int SLOT_HEAD = 0;
    private static final int SLOT_SHOULDERS = 2;
    private static final int SLOT_BODY = 3;
    private static final int SLOT_CHEST = 4;
    private static final int SLOT_WAIST = 5;
    private static final int SLOT_LEGS = 6;
    private static final int SLOT_FEET = 7;
    private static final int SLOT_WRISTS = 8;
    private static final int SLOT_HANDS = 9;
    private static final int SLOT_BACK = 14;
    private static final int SLOT_TABARD = 18;

    private static final int[] MIRROR_SLOTS = {
            SLOT_HEAD, SLOT_SHOULDERS, SLOT_BODY, SLOT_CHEST, SLOT_WAIST, SLOT_LEGS,
            SLOT_FEET, SLOT_WRISTS, SLOT_HANDS, SLOT_BACK, SLOT_TABARD
    };

    private CompanionAppearance() {}

    /** Apply race/class/gender, clone flag, mirror aura, and weapon virtual items. */
    public static void applyOnSpawn(Creature body, Player snap, ItemCatalog mgr) {
        if (body == null || snap == null) {
            return;
        }
        body.unitClass = snap.clazz;
        int bytes0 = (snap.race & 0xFF)
                | ((snap.clazz & 0xFF) << 8)
                | ((snap.gender & 0xFF) << 16)
                | ((snap.powerType & 0xFF) << 24);
        body.setInt(UpdateFields.UNIT_FIELD_BYTES_0, bytes0);
        int f2 = body.getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 | UNIT_FLAG2_CLONED);
        body.mirrorImageCasterGuid = snap.guid;
        if (!body.hasAura(WorldSession.SPELL_MIRROR_IMAGE)) {
            body.auras.add(new Unit.Aura(WorldSession.SPELL_MIRROR_IMAGE, 0, 1));
        }
        applyVirtualWeapons(body, snap, mgr);
        copyMeleeStats(body, snap);
    }

    /**
     * The client draws a copy of a player for whoever has the flag. An animal is an ordinary creature without weapons in
     * its claws.
     */
    static void dress(Creature body, Player snap, ItemCatalog mgr) {
        int flags = body.getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS_2, body.looks.showsForm() ? flags & ~UNIT_FLAG2_CLONED : flags | UNIT_FLAG2_CLONED);
        if (body.looks.showsForm()) {
            for (int slot = 0; slot < 3; slot++) {
                body.clearVirtualItem(slot);
            }
        } else {
            applyVirtualWeapons(body, snap, mgr);
        }
    }

    static void applyVirtualWeapons(Creature body, Player snap, ItemCatalog mgr) {
        applyVirtualSlot(body, 0, snap.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND), mgr);
        applyVirtualSlot(body, 1, snap.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND), mgr);
        applyVirtualSlot(body, 2, snap.itemAt(0, Player.EQUIPMENT_SLOT_RANGED), mgr);
    }

    /**
     * CMaNGOS {@code Creature::SetVirtualItem(slot, item_id)} — always resolve from
     * {@code item_template}. Preferring {@link Item#displayId} breaks when that field holds the
     * item entry (ItemDisplayInfo 2362 has empty .mdx → untextured cube on 8606).
     */
    private static void applyVirtualSlot(Creature body, int virtSlot, Item it, ItemCatalog mgr) {
        if (it == null || it.entry <= 0) {
            body.clearVirtualItem(virtSlot);
            return;
        }
        ItemTemplate t = mgr != null ? mgr.item(it.entry) : null;
        if (t == null || t.displayId <= 0 || t.displayId == it.entry) {
            body.clearVirtualItem(virtSlot);
            return;
        }
        body.setVirtualItem(virtSlot, t.displayId, t.itemClass, t.subClass, t.unk, t.material,
                t.inventoryType, t.sheath);
    }

    private static final int SCHOOLS = 7;

    static void copyMeleeStats(Creature body, Player snap) {
        float min = snap.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        float max = snap.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE);
        int atk = snap.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        if (min <= 0f && max <= 0f) {
            min = 1f;
            max = 3f;
        }
        if (atk <= 0) {
            atk = 2000;
        }
        body.applyCombatStats(min, max, atk, 1.5f);
        for (int field : new int[] {UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE, UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE,
                UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE}) {
            body.setFloat(field, snap.getFloat(field));
        }
        for (int school = 0; school < SCHOOLS; school++) {
            body.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + school,
                    snap.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + school));
        }
        body.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + Unit.OFF_ATTACK,
                snap.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + Unit.OFF_ATTACK));
        body.setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, snap.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED));
        body.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, snap.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER));
    }

    /**
     * SMSG_MIRRORIMAGE_DATA: how to draw {@code clone}. The client also takes it without having asked, and then draws the
     * body anew (Wow.exe 0x61B040). {@code who} null: the race alone.
     */
    public static byte[] encodeLook(Creature clone, Player who, ItemCatalog mgr) {
        WowBuffer out = new WowBuffer(68);
        out.putU64(clone.guid);
        out.putU32(clone.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        int bytes0 = clone.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        out.putU8(bytes0 & 0xFF);
        out.putU8((bytes0 >> 16) & 0xFF);
        int[] face = who == null ? new int[5] : new int[] {who.skin, who.face, who.hairStyle, who.hairColor, who.facialHair};
        for (int part : face) {
            out.putU8(part & 0xFF);
        }
        out.putU32(who == null ? 0 : who.guildId);
        for (int display : mirrorEquipmentDisplays(who, mgr)) {
            out.putU32(display);
        }
        return out.array();
    }

    /** Eleven equipment display ids for SMSG_MIRRORIMAGE_DATA (CMaNGOS slot order). */
    public static int[] mirrorEquipmentDisplays(Player snap, ItemCatalog mgr) {
        int[] out = new int[11];
        if (snap == null) {
            return out;
        }
        int flags = snap.getInt(UpdateFields.PLAYER_FLAGS);
        for (int i = 0; i < MIRROR_SLOTS.length; i++) {
            int slot = MIRROR_SLOTS[i];
            if (slot == SLOT_HEAD && (flags & Player.PLAYER_FLAGS_HIDE_HELM) != 0) {
                continue;
            }
            if (slot == SLOT_BACK && (flags & Player.PLAYER_FLAGS_HIDE_CLOAK) != 0) {
                continue;
            }
            out[i] = displayInSlot(snap, slot, mgr);
        }
        return out;
    }

    public static int displayInSlot(Player snap, int slot, ItemCatalog mgr) {
        Item it = snap.itemAt(0, slot);
        if (it == null || it.entry <= 0) {
            return 0;
        }
        if (mgr != null) {
            ItemTemplate t = mgr.item(it.entry);
            if (t != null && t.displayId > 0 && t.displayId != it.entry) {
                return t.displayId;
            }
        }
        // Fallback only when template missing; never send entry-as-display (empty ItemDisplayInfo).
        if (it.displayId > 0 && it.displayId != it.entry) {
            return it.displayId;
        }
        return 0;
    }

    /** Resolve appearance source: live caster, else companion snapshot matching mirrorImageCasterGuid. */
    public static Player resolveAppearanceSource(Player viewer, Creature clone, org.tbc.world.world.World world) {
        if (clone == null) {
            return null;
        }
        Player live = world != null ? world.maps.playerByGuid(clone.mirrorImageCasterGuid) : null;
        if (live != null) {
            return live;
        }
        if (viewer != null && viewer.companions != null) {
            for (Companion c : viewer.companions) {
                if (c == null) {
                    continue;
                }
                if (c.worldBody() == clone || c.sourceGuid() == clone.mirrorImageCasterGuid) {
                    return c.snapshot();
                }
            }
        }
        return null;
    }
}
