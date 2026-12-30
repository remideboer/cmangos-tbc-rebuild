package org.tbc.world.spell;

import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.AuraAnswers;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.effects.ItemEffects;

/**
 * A spell that gives an item when its target dies during it, such as Drain Soul with its Soul Shard (CMaNGOS
 * Aura::HandleChannelDeathItem).
 */
public final class ChannelDeathItems {
    private static final int SOUL_SHARD = 6265;
    private static final long DRAIN_SOUL = 0x4000L;

    private ChannelDeathItems() {
    }

    /**
     * Grant pending death-items to each aura caster, then clear the list.
     * Soul Shard (6265): one award per caster+item on the victim.
     *
     * @return number of createItem successes
     */
    public static int grantOnDeath(Unit victim, SpellEngine eng) {
        if (victim == null || eng == null) {
            return 0;
        }
        int granted = 0;
        var list = victim.answers.channelDeathItems();
        java.util.HashSet<Long> awardedShardCasters = new java.util.HashSet<>();
        for (AuraAnswers.ChannelDeathItem cdi : list) {
            Unit caster = cdi.caster();
            if (!(caster instanceof Player p) || !p.alive()) {
                continue;
            }
            if (cdi.itemId() == SOUL_SHARD) {
                if (eng.rules.of(cdi.spellId()).familyFlags() == DRAIN_SOUL) {
                    ClassTalents.soulDrained(eng, p);
                }
                if (!worthy(p, victim) || !awardedShardCasters.add(p.guid)) {
                    continue;
                }
            }
            if (ItemEffects.createItem(eng, p, cdi.itemId(), cdi.count(), 0L, p.session == null ? null : p.session::send) != null) {
                granted++;
            }
        }
        victim.answers.clearChannelDeathItems();
        return granted;
    }

    /** A shard asks for a soul that is worth something, of an enemy that nobody else fought first. */
    private static boolean worthy(Player p, Unit victim) {
        return XpFormulas.worth(p.level, victim.level)
                && (!(victim instanceof Creature c) || c.taggedBy == 0 || c.taggedBy == p.guid);
    }
}
