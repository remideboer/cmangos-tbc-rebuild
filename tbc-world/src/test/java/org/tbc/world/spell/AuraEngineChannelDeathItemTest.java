package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-233 — SPELL_AURA_CHANNEL_DEATH_ITEM (86).
 * CMaNGOS HandleChannelDeathItem: on AURA_REMOVE_BY_DEATH, create EffectItemType × amount for caster.
 */
class AuraEngineChannelDeathItemTest {
    /** Drain Soul–style: misc = Soul Shard 6265, amount 1. */
    private static final int SOUL_SHARD = 6265;
    private static final SpellInfo DRAIN_SOUL = new SpellInfo(
            1120, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM, 0, 0, 1, 1, 0f, SOUL_SHARD);

    @Test
    void applyAuraWhenChannelDeathItemShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM));
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setHealth(100);
        eng.apply(caster, victim, DRAIN_SOUL);
        assertTrue(victim.hasAura(1120));
        assertEquals(1, victim.answers.channelDeathItems().size());
        assertEquals(SOUL_SHARD, victim.answers.channelDeathItems().get(0).itemId());
        assertEquals(1, victim.answers.channelDeathItems().get(0).count());
    }

    @Test
    void grantOnDeathWhenChannelDeathItemShouldCreateItemForCaster() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        victim.setHealth(50);
        eng.apply(caster, victim, DRAIN_SOUL);

        int granted = ChannelDeathItems.grantOnDeath(victim, eng);

        assertEquals(1, granted);
        assertEquals(1, caster.items.size());
        Item it = caster.items.values().iterator().next();
        assertEquals(SOUL_SHARD, it.entry);
        assertEquals(1, it.count);
        assertTrue(victim.answers.channelDeathItems().isEmpty());
    }

    @Test
    void grantOnDeathWhenDuplicateShardAuraShouldAwardOnce() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature victim = new Creature();
        victim.guid = 10L;
        victim.setHealth(50);
        eng.apply(caster, victim, DRAIN_SOUL);
        eng.apply(caster, victim, new SpellInfo(
                17877, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM,
                0, 0, 1, 1, 0f, SOUL_SHARD));

        assertEquals(1, ChannelDeathItems.grantOnDeath(victim, eng));
        assertEquals(1, caster.items.size());
    }

    @Test
    void unapplyWhenNotDeathShouldNotCreateItem() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature victim = new Creature();
        victim.setHealth(100);
        eng.apply(caster, victim, DRAIN_SOUL);
        eng.auras().unapply(caster, victim, DRAIN_SOUL);
        assertTrue(victim.answers.channelDeathItems().isEmpty());
        assertEquals(0, caster.items.size());
    }

    @Test
    void applyWhenDeadOrZeroCountOrItemOrNoCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.setHealth(100);
        Creature dead = new Creature();
        dead.setHealth(0);
        eng.apply(caster, dead, DRAIN_SOUL);
        assertTrue(dead.answers.channelDeathItems().isEmpty());

        Creature victim = new Creature();
        victim.setHealth(100);
        eng.apply(caster, victim, new SpellInfo(
                1121, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM,
                0, 0, 0, 0, 0f, SOUL_SHARD));
        assertTrue(victim.answers.channelDeathItems().isEmpty());
        eng.apply(caster, victim, new SpellInfo(
                1122, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM,
                0, 0, 1, 1, 0f, 0));
        assertTrue(victim.answers.channelDeathItems().isEmpty());
        eng.apply(null, victim, DRAIN_SOUL);
        assertTrue(victim.answers.channelDeathItems().isEmpty());
        assertEquals(0, ChannelDeathItems.grantOnDeath(null, eng));
        assertEquals(0, ChannelDeathItems.grantOnDeath(victim, null));
        new AuraEngine().apply(null, null, DRAIN_SOUL);
        new AuraEngine().unapply(null, null, DRAIN_SOUL);
    }
}
