package org.tbc.world.companion;

import org.tbc.world.entity.AuraList;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.PersistedAuraRestore;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Companion world bodies are creatures. Auras cast on the body are the represented
 * character's auras: they stay on that character for login, and a new body receives them.
 */
public final class CompanionAuraMirror {
    private static boolean syncing;

    private CompanionAuraMirror() {
    }

    /** Copy the character's auras onto a fresh body and re-apply their modifiers. */
    public static void replay(World world, Creature body, Player snap) {
        boolean any = false;
        for (Unit.Aura aura : List.copyOf(snap.auras)) {
            if (skip(aura.spellId()) || body.hasAura(aura.spellId())) {
                continue;
            }
            body.auras.add(copy(aura));
            any = true;
        }
        if (!any) {
            return;
        }
        long now = world.nowMs();
        PersistedAuraRestore.restore(world.spells, body, now > 0 ? now : System.currentTimeMillis());
    }

    /** Later adds, refreshes, and removals on the body update the character. */
    public static void watch(Creature body, Player snap) {
        body.representedCharacter = snap;
        ((AuraList) body.auras).onChange(() -> sync(body, snap));
    }

    public static void unwatch(Creature body) {
        body.representedCharacter = null;
        ((AuraList) body.auras).onChange(null);
    }

    private static void sync(Creature body, Player snap) {
        if (syncing || snap == null) {
            return;
        }
        syncing = true;
        try {
            List<Unit.Aura> incoming = new ArrayList<>();
            for (Unit.Aura aura : body.auras) {
                if (!skip(aura.spellId())) {
                    incoming.add(copy(aura));
                }
            }
            boolean persist = !same(snap.auras, incoming);
            snap.auras.clear();
            snap.auras.addAll(incoming);
            if (persist) {
                snap.companionSavePending = true;
            }
        } finally {
            syncing = false;
        }
    }

    private static boolean skip(int spellId) {
        return spellId <= 0 || spellId == WorldSession.SPELL_MIRROR_IMAGE;
    }

    private static boolean same(List<Unit.Aura> current, List<Unit.Aura> incoming) {
        if (current.size() != incoming.size()) {
            return false;
        }
        for (int i = 0; i < current.size(); i++) {
            Unit.Aura held = current.get(i);
            Unit.Aura next = incoming.get(i);
            if (held.spellId() != next.spellId()
                    || held.durationMs() != next.durationMs()
                    || held.stacks() != next.stacks()
                    || held.mechanic() != next.mechanic()
                    || held.expireAtMs() != next.expireAtMs()
                    || held.amplitudeMs() != next.amplitudeMs()
                    || held.casterGuid() != next.casterGuid()) {
                return false;
            }
        }
        return true;
    }

    private static Unit.Aura copy(Unit.Aura aura) {
        return new Unit.Aura(aura.spellId(), aura.durationMs(), aura.stacks(), aura.mechanic(),
                aura.expireAtMs(), aura.amplitudeMs(), aura.nextTickAtMs(), aura.casterGuid());
    }
}
