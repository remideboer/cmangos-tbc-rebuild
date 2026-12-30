package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

/** Spells of a companion that do nothing but run a script: Execute, Holy Shock, Life Tap, Preparation. */
final class CompanionScripts {
    private CompanionScripts() {
    }

    /** False when {@code sp} has more to it than a script. */
    static boolean finish(World world, Player owner, Creature body, Unit target, SpellEngine.SpellInfo sp,
            BiConsumer<Integer, byte[]> send) {
        if (!DummySpells.only(sp)) {
            return false;
        }
        long now = world.nowMs();
        // Before the script: Readiness clears cooldowns, but not its own.
        owner.companion.snapshot().cooldowns.add(world.spells.categories.forSpell(sp.id(), sp.recoveryMs()), now);
        send.accept(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(owner.pet.guid, target.guid, sp.id(), now,
                SpellCastTargets.unit(target.guid)));
        Runnable script = () -> DummySpells.byCompanion(world.spells, body, world.mapOf(body), target, sp, now, send);
        if (target instanceof Creature foe && !CompanionOrders.friend(owner, foe)) {
            world.pullOrRetarget(body, foe, owner);
            CompanionBlows.script(world, owner, body, foe, sp, script);
        } else {
            script.run();
            CompanionChannel.startOnItself(world, body, world.spells.info(DummySpells.channelOf(sp.id())));
        }
        return true;
    }
}
