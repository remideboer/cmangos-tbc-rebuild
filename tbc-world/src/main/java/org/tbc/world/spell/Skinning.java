package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

/**
 * Skinning a corpse: what may be skinned, the skill it asks for, and the hide that comes of it
 * (SPELL_EFFECT_SKINNING).
 */
public final class Skinning {
    /** CreatureTypeFlags. */
    private static final int SKIN_WITH_HERBALISM = 0x4000;
    private static final int SKIN_WITH_MINING = 0x8000;

    private Skinning() {}

    /** CreatureInfo::GetRequiredLootSkill: some elementals and plants are mined or picked. */
    static int skillFor(ObjectMgr objects, Creature c) {
        CreatureTemplate t = objects == null ? null : objects.creature(c.entry);
        int flags = t == null ? 0 : t.typeFlags();
        return (flags & SKIN_WITH_HERBALISM) != 0 ? Content.SKILL_HERBALISM
                : (flags & SKIN_WITH_MINING) != 0 ? Content.SKILL_MINING : Content.SKILL_SKINNING;
    }

    /** Five times the level of the beast, and less than that below skill 100. */
    static int required(Creature c, int skill) {
        return Math.max(0, skill < 100 ? (c.level - 10) * 10 : c.level * 5);
    }

    /** The hide comes off. {@link #show} opens the window, once the cast is over. */
    public static void open(Unit caster, Unit target, ObjectMgr objects, IntSupplier gatherRoll) {
        if (!(caster instanceof Player p) || !(target instanceof Creature c)) {
            return;
        }
        if ((c.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE) == 0) {
            return;
        }
        c.clearSkinnableFlag();
        c.skinned = true;
        int skill = skillFor(objects, c);
        int pure = p.skills.skillValue(skill);
        if (pure > 0) {
            int mult = c.rank > 0 ? 2 : 1;
            p.skills.updateGatherSkill(skill, pure, required(c, pure), mult,
                    gatherRoll != null ? gatherRoll : () -> 1);
        }
        fill(objects, p, c);
        p.lootWindows.showSkinningLoot(c.guid);
        p.lootGuid = c.guid;
    }

    /**
     * The loot window of the hide. It must come after SMSG_SPELL_GO, as in CMaNGOS Spell::cast: that packet ends the
     * cast animation in the client, and the client closes an open loot window with it (Wow.exe 0x617a30).
     */
    static void show(Player p, Creature c, BiConsumer<Integer, byte[]> send) {
        if (c != null && c.skinned && p.lootGuid == c.guid) {
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, encode(c));
        }
    }

    private static void fill(ObjectMgr objects, Player p, Creature c) {
        if (objects == null || objects.skinning == null) {
            return;
        }
        Integer lootId = objects.skinning.lootIdByEntry.get(c.entry);
        if (lootId == null || lootId <= 0) {
            return;
        }
        List<LootRow> rows = objects.skinning.rows.get(lootId);
        if (rows == null) {
            return;
        }
        c.clearLoot();
        c.taggedBy = p.guid;
        objects.loot.roll(rows, p, c.lootItems);
    }

    private static byte[] encode(Creature c) {
        WowBuffer b = new WowBuffer(16 + c.lootItems.size() * 26);
        b.putU64(c.guid);
        b.putU8(Gathering.LOOT_CLIENT_GATHER);
        b.putU32(0);
        b.putU8(c.lootItems.size());
        for (LootSlot it : c.lootItems) {
            it.write(b);
        }
        return b.array();
    }
}
