package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

/**
 * SPELL_AURA_CHANNEL_DEATH_ITEM — create EffectItemType on AURA_REMOVE_BY_DEATH
 * (CMaNGOS Aura::HandleChannelDeathItem).
 */
public final class ChannelDeathItems {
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
        var list = victim.channelDeathItems();
        java.util.HashSet<Long> awardedShardCasters = new java.util.HashSet<>();
        for (Unit.ChannelDeathItem cdi : list) {
            Unit caster = cdi.caster();
            if (!(caster instanceof Player p) || !p.alive()) {
                continue;
            }
            if (cdi.itemId() == 6265) {
                if (!awardedShardCasters.add(p.guid)) {
                    continue;
                }
            }
            long guid = p.items.size() + 1L;
            if (eng.createItem(p, cdi.itemId(), cdi.count(), guid) != null) {
                granted++;
            }
        }
        victim.clearChannelDeathItems();
        return granted;
    }
}
