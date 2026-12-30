package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Which known spells the client shows. A spell with a {@code forward_spellid} in SkillLineAbility.dbc (paladin auras,
 * Heroic Strike, professions) gives way to its next rank: Player::addSpell keeps the lower rank but inactive, and
 * SendInitialSpells leaves it out. Spells without one (Frostbolt, Holy Light) keep every rank in the book.
 *
 * <p>Works with: {@code LoginBurst} (sends the list), {@link SkillLineAbility} (which spell takes the place of which).
 */
public final class SpellBook {
    private static final int MAX_RANKS = 32;
    private static final int SPELL_ID_MASK = 0xFFFFFF;

    private SpellBook() {
    }

    /** SpellMgr::GetSpellBookSuccessorSpellId; 0 when no rank replaces it. */
    static int successor(SkillLineAbility catalog, int spell) {
        for (SkillLineAbility.Entry e : catalog.entriesBySpell(spell)) {
            if (e.forwardSpell() != 0) {
                return e.forwardSpell();
            }
        }
        return 0;
    }

    /** {@code higher} is a rank that comes somewhere after {@code lower}. */
    public static boolean isLaterRank(SkillLineAbility catalog, int lower, int higher) {
        int next = successor(catalog, lower);
        for (int i = 0; i < MAX_RANKS && next != 0; i++) {
            if (next == higher) {
                return true;
            }
            next = successor(catalog, next);
        }
        return false;
    }

    /** The highest known rank that took the place of {@code spell}, or the spell itself. */
    public static int shown(Player p, SkillLineAbility catalog, int spell) {
        int best = spell;
        int next = successor(catalog, spell);
        for (int i = 0; i < MAX_RANKS && next != 0; i++) {
            if (p.spells.contains(next)) {
                best = next;
            }
            next = successor(catalog, next);
        }
        return best;
    }

    /** The spells for SMSG_INITIAL_SPELLS. */
    public static List<Integer> active(Player p, SkillLineAbility catalog) {
        List<Integer> out = new ArrayList<>();
        for (int spell : p.spells) {
            if (shown(p, catalog, spell) == spell) {
                out.add(spell);
            }
        }
        return out;
    }

    /** Spell buttons follow to the rank the client knows. Items and macros have another type byte and stay. */
    public static void upgradeButtons(Player p, SkillLineAbility catalog) {
        for (int i = 0; i < p.actionButtons.length; i++) {
            int spell = p.actionButtons[i];
            if (spell != 0 && (spell & ~SPELL_ID_MASK) == 0) {
                p.actionButtons[i] = shown(p, catalog, spell);
            }
        }
    }

    /**
     * Tells the client about a spell that was just added to {@link Player#spells}: SMSG_SUPERCEDED_SPELL for a rank
     * that it replaces, else SMSG_LEARNED_SPELL, and nothing when a higher rank is already known.
     */
    public static void sendLearned(Player p, SkillLineAbility catalog, int spell, BiConsumer<Integer, byte[]> send) {
        if (shown(p, catalog, spell) != spell) {
            return;
        }
        int replaced = replacedBy(p, catalog, spell);
        if (replaced == 0) {
            WowBuffer learned = new WowBuffer(4);
            learned.putU32(spell);
            send.accept(Opcodes.SMSG_LEARNED_SPELL, learned.array());
            return;
        }
        WowBuffer superseded = new WowBuffer(4);
        superseded.putU16(replaced);
        superseded.putU16(spell);
        send.accept(Opcodes.SMSG_SUPERCEDED_SPELL, superseded.array());
    }

    /** The known spell whose next known rank is {@code spell}; 0 when there is none. */
    private static int replacedBy(Player p, SkillLineAbility catalog, int spell) {
        for (int known : p.spells) {
            int next = successor(catalog, known);
            for (int i = 0; i < MAX_RANKS && next != 0 && !p.spells.contains(next); i++) {
                next = successor(catalog, next);
            }
            if (next == spell) {
                return known;
            }
        }
        return 0;
    }
}
