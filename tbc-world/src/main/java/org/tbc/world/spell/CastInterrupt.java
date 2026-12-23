package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/** CMaNGOS Unit::CastStop: a unit that loses control of itself loses its cast bar and its channel. */
public final class CastInterrupt {
    private static final int NO_CONTROL = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_FLEEING | Unit.UNIT_FLAG_CONFUSED;

    private CastInterrupt() {
    }

    /** SetStunned, SetFleeing, SetConfused and death stop every spell of the caster. */
    public static boolean unable(Player p) {
        return !p.alive() || (p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & NO_CONTROL) != 0;
    }

    /** Cast bar: SMSG_SPELL_FAILURE and SMSG_CAST_RESULT. Channel: MSG_CHANNEL_UPDATE 0. */
    public static void stop(SpellEngine engine, Player p) {
        engine.cancelCast(p, 0);
        engine.cancelChannel(p, p.session == null ? null : p.session::send);
        p.interruptCast();
    }
}
