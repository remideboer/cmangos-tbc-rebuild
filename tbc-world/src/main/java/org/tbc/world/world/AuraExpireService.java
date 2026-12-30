package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraFarewells;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellEngine;

import java.util.Collection;
import java.util.function.LongSupplier;

/** Every tick: auras whose time is over come off (CMaNGOS Unit::_UpdateSpells, AURA_REMOVE_BY_EXPIRE). */
public final class AuraExpireService {
    private AuraExpireService() {}

    public static void expireMaps(Collection<GameMap> maps, SpellEngine spells, LongSupplier nowMs) {
        long now = nowMs.getAsLong();
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                expireUnit(m, p, now, spells);
            }
            for (Creature c : m.creaturesNearPlayers(GameMap.VISIBILITY, now)) {
                if (!DeathAuras.due(c)) {
                    expireUnit(m, c, now, spells);
                }
            }
        }
    }

    static void expireUnit(GameMap m, Unit u, long now, SpellEngine spells) {
        var broadcast = Broadcaster.nearbyAndSelfSink(m, u, GameMap.VISIBILITY);
        AuraSlots.expireTimed(u, now, broadcast, spellId -> {
            u.auras.stream().filter(a -> a.spellId() == spellId && a.expireAtMs() > 1).findFirst()
                    .ifPresent(a -> AuraFarewells.expired(spells, m, u, a, now));
            SheetDiff sheet = SheetDiff.of(u);
            AuraRemoval.unapply(spells, u, spellId);
            if (u instanceof Player p && p.session != null) {
                AuraRemoval.sendValues(spells, p, spellId, p.session::send);
            }
            sheet.send(m);
        }, (casterGuid, spellId) -> {
            Player caster = m.players.get(casterGuid);
            if (caster != null && caster.session != null) {
                AuraSlots.sendClearExtraAuraInfo(u, spellId, caster.session::send);
            }
        });
    }
}
