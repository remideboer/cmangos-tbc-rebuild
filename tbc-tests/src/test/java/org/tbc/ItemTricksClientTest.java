package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-739 to 741: items that change a creature or the bags of the player, as the client sees it. */
class ItemTricksClientTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int GADGET = 70_500;
    private static final int QUEST = 9_874;
    private static final int LIQUID_FIRE = 32_146;
    private static final int SHATARI_TORCH = 39_189;
    private static final int FLAMES = 39_199;
    private static final int POLLY_EATS = 9_976;
    private static final int POLLY_JR = 9_998;

    /** Right-click on an item whose spell is {@code spell}. */
    private void use(int spell, Creature target) {
        spell(spell, SpellEngine.EFFECT_DUMMY, 0, 0);
        click(spell, target);
    }

    private void click(int spell, Creature target) {
        ItemTemplate t = new ItemTemplate();
        t.entry = GADGET;
        t.spellId[0] = spell;
        world.objectMgr.items.put(GADGET, t);
        Item it = new Item(world.nextItemGuid(), GADGET);
        it.slot = 23;
        p.items.values().removeIf(i -> i.entry == GADGET);
        p.items.put((int) it.guid, it);
        client.clear();
        WowBuffer b = new WowBuffer(48);
        b.putU8(255);
        b.putU8(it.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(it));
        b.putU32(target == null ? 0 : SpellCastTargets.UNIT);
        if (target != null) {
            b.putPackedGuid(target.guid);
        }
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
    }

    private boolean gone(Creature c) {
        return packets(Opcodes.SMSG_DESTROY_OBJECT).stream()
                .anyMatch(b -> new WowBuffer(b).getU64() == c.guid) && c.corpseRemoved;
    }

    private void asks(int creature, int spell) {
        world.objectMgr.quests.put(QUEST, new QuestTemplate(QUEST, "Quest", 1, 0, 0, "", "", creature, 10));
        world.objectMgr.questExtras.put(QUEST, new QuestExtras(spell, 0, 0, 0, 0, 0f, 0f, 0, 0, 0, 0));
        p.questLogId[0] = QUEST;
        p.questLogCounts[0][0] = 0;
    }

    /** TP-SL34-739 */
    @Test
    void aBurnedCorpseShouldCountOnceAndDisappear() {
        Creature villager = npc(FRIENDLY, 3);
        asks(villager.entry, LIQUID_FIRE);
        use(LIQUID_FIRE, villager);
        assertTrue(gone(villager));
        assertFalse(client.saw(Opcodes.SMSG_LOG_XPGAIN), "burned, not slain");
        assertEquals(1, packets(Opcodes.SMSG_QUESTUPDATE_ADD_KILL).size());
        assertEquals(1, p.questLogCounts[0][0]);

        Creature corpse = npc(FRIENDLY, 4);
        asks(corpse.entry, 0);
        spell(FLAMES, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0);
        use(SHATARI_TORCH, corpse);
        assertTrue(corpse.hasAura(FLAMES));
        assertEquals(1, p.questLogCounts[0][0]);
        use(SHATARI_TORCH, corpse);
        assertEquals(1, p.questLogCounts[0][0], "it burns already");
        run(9_000);
        assertFalse(corpse.corpseRemoved);
        run(1_500);
        assertTrue(gone(corpse));
    }

    /** TP-SL34-740 */
    @Test
    void aCaughtOrFedCreatureShouldLeaveTheWorld() {
        Creature pup = npc(FRIENDLY, 3);
        use(15_998, pup);
        assertTrue(gone(pup));

        Creature sentry = npc(FRIENDLY, 3);
        asks(sentry.entry, 0);
        world.spells.catalog.putTemplate(45_009, SpellEngine.EFFECT_KILL_CREDIT_GROUP, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, sentry.entry, 0, 0);
        use(44_997, sentry);
        assertTrue(gone(sentry));
        assertEquals(1, p.questLogCounts[0][0]);

        int junior = 7_168;
        world.objectMgr.creatures.put(junior, new CreatureTemplate(junior, "Polly Jr.", 1, MONSTER, 100, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(POLLY_JR, SpellEngine.EFFECT_SUMMON, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, junior, 0, 0);
        Creature polly = npc(FRIENDLY, 3);
        use(POLLY_EATS, polly);
        run(300);
        assertTrue(gone(polly));
        assertTrue(map.creatures.values().stream().anyMatch(c -> c.entry == junior));
    }

    /** TP-SL34-741 */
    @Test
    void anItemMayDependOnTheCreatureItIsUsedOn() {
        spell(26_636, SpellEngine.EFFECT_DUMMY, 0, 0);
        spell(26_649, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40);
        Creature passer = npc(MONSTER, 3);
        use(26_374, passer);
        assertEquals(HEALTH, passer.health());
        world.objectMgr.creatures.put(15_467, new CreatureTemplate(15_467, "Omen", 1, MONSTER, HEALTH, 1, 0, "", "", 0));
        Creature omen = place(15_467, 4);
        use(26_374, omen);
        assertEquals(HEALTH - 40, omen.health());

        Creature ooze = npc(MONSTER, 5);
        spell(42_490, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0);
        spell(42_483, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0);
        use(42_489, ooze);
        assertFalse(ooze.hasAura(42_483), "not energized");
        world.spells.apply(p, p, world.spells.catalog.info(42_490), world.nowMs());
        use(42_489, ooze);
        assertTrue(ooze.hasAura(42_483));
    }

    /** TP-SL34-742 */
    @Test
    void anItemThatHurtsShouldStartAFightAndKill() {
        int deathRay = 13_279;
        spell(deathRay, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100);
        Creature victim = npc(MONSTER, 8);
        click(deathRay, victim);
        assertEquals(HEALTH - 100, victim.health());
        assertTrue(victim.inCombat);
        assertEquals(p.guid, victim.victim);

        victim.setHealth(50);
        click(deathRay, victim);
        assertFalse(victim.alive());
        assertTrue(client.saw(Opcodes.SMSG_LOG_XPGAIN));
        assertEquals(p.guid, victim.taggedBy);
        assertFalse(victim.corpseRemoved);
    }

    /** TP-SL34-741 */
    @Test
    void anItemMayMakeAnotherOneOrLiftACurse() {
        int bone = 13_159;
        ItemTemplate dust = new ItemTemplate();
        dust.entry = bone;
        dust.stackable = 20;
        world.objectMgr.items.put(bone, dust);
        world.spells.catalog.putTemplate(17_270, SpellEngine.EFFECT_CREATE_ITEM, 0, 1, 0, 1, 1, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, bone, 0, 0);
        use(17_271, null);
        assertEquals(1, p.items.values().stream().filter(i -> i.entry == bone).count());
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT));

        spell(23_170, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0);
        world.spells.apply(p, p, world.spells.catalog.info(23_170), world.nowMs());
        assertTrue(p.hasAura(23_170));
        use(23_645, null);
        assertFalse(p.hasAura(23_170));
    }

    /** TP-SL34-741 */
    @Test
    void aCostumeShouldChangeTheModel() {
        world.objectMgr.creatures.put(15_373, model(15_373, 15_510));
        world.spells.catalog.putTemplate(24_708, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_TRANSFORM, 1, 0, 0, 0,
                100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 15_373, 0, 0);
        int before = p.getInt(UpdateFields.UNIT_FIELD_DISPLAYID);
        use(24_717, null);
        assertEquals(15_510, p.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertTrue(before != 15_510);
        assertEquals(List.of(24_717, 24_708), packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).map(b -> {
            b.getPackedGuid();
            b.getPackedGuid();
            return b.getU32();
        }).toList());
    }

    private static CreatureTemplate model(int entry, int display) {
        return new CreatureTemplate(entry, "Look", display, FRIENDLY, 100, 1, 0, "", "", 0);
    }
}
