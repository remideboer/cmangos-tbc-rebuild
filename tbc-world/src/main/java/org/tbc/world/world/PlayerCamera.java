package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

/** Camera::ResetView: a player who looked through the eyes of another looks through the own again when that is over. */
final class PlayerCamera {
    private PlayerCamera() {
    }

    static void attend(World world, Player p) {
        long at = p.charms.farSightGuid();
        if (at == 0L || p.charms.steers(at) || p.channeling && looksFar(world.spells.catalog.info(p.channelSpell))) {
            return;
        }
        Unit eyes = world.maps.unitByGuid(world.map(p.mapId, p.instanceId), at);
        if (eyes == null || eyes.auras.stream().noneMatch(a -> a.casterGuid() == p.guid && lends(world, a.spellId()))) {
            p.charms.setFarSightGuid(0L);
            p.charms.setCameraViewGuid(0L);
        }
    }

    /** Mind Vision: the target carries an aura that lends its eyes to the caster. */
    private static boolean lends(World world, int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        return sp != null && (sp.aura() == AuraEngine.SPELL_AURA_BIND_SIGHT
                || sp.aura() == AuraEngine.SPELL_AURA_FAR_SIGHT);
    }

    private static boolean looksFar(SpellInfo sp) {
        return sp != null && sp.effect() == SpellEngine.EFFECT_ADD_FARSIGHT;
    }
}
