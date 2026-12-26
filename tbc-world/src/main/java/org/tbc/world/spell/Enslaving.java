package org.tbc.world.spell;

import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Set;

/**
 * The cast of Enslave Demon, Mind Control and other spells with which a player takes control of a creature. What the creature does
 * from then on is in {@code world.Enslaved}.
 */
public final class Enslaving {
    /** SPELL_ATTR_EX_DISMISS_PET_FIRST among the spells that charm: the ranks of Enslave Demon and Mind Control. */
    private static final Set<Integer> DISMISSES_PET = Set.of(1098, 11725, 11726, 605, 10911, 10912);
    private static final int SPELL_FAILED_ALREADY_HAVE_CHARM = 0x05;
    private static final int SPELL_FAILED_ALREADY_HAVE_SUMMON = 0x06;
    private static final int SPELL_FAILED_CANT_BE_CHARMED = 0x0C;
    private static final int SPELL_FAILED_CHARMED = 0x16;
    private static final int SPELL_FAILED_HIGHLEVEL = 0x22;
    private static final int SPELL_FAILED_TARGET_IS_PLAYER_CONTROLLED = 0x71;

    private Enslaving() {
    }

    /** Spell::CheckCast. A companion has the place on the bar that the creature would get, so then it is refused. */
    static int castError(SpellEngine e, Player p, Unit target, SpellInfo sp) {
        boolean charming = p.pet != null && p.pet.enslaved;
        if (!charms(sp)) {
            return charming && callsPet(e, sp) ? SPELL_FAILED_ALREADY_HAVE_CHARM : 0;
        }
        if (charming && !DISMISSES_PET.contains(sp.id())) {
            return SPELL_FAILED_ALREADY_HAVE_CHARM;
        }
        if (CompanionService.companionCount(p) > 0) {
            return SPELL_FAILED_ALREADY_HAVE_SUMMON;
        }
        if (!(target instanceof Creature c)) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        if (CreatureCharm.charmed(c)) {
            return SPELL_FAILED_CHARMED;
        }
        if (c.level > e.rules.growth.grown(p, sp.id(), 0, sp.minDmg())) {
            return SPELL_FAILED_HIGHLEVEL;
        }
        if (c.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY) == 0L) {
            return 0;
        }
        return c.playerControlled() ? SPELL_FAILED_TARGET_IS_PLAYER_CONTROLLED : SPELL_FAILED_CANT_BE_CHARMED;
    }

    /** Spell::cast: Enslave Demon sends the own demon away and lets go of the last one, also when it is resisted. */
    static void makeRoom(SpellEngine e, Player p, GameMap map, SpellInfo sp) {
        if (!DISMISSES_PET.contains(sp.id()) || p.pet == null || !p.pet.summoned) {
            return;
        }
        GameMap before = e.effectMap;
        e.effectMap = map;
        try {
            HunterTame.dismiss(e, p);
        } finally {
            e.effectMap = before;
        }
    }

    /** The aura goes; {@code world.Enslaved} sees to the rest at the next step. */
    public static void letGo(SpellEngine e, Player p, Pet pet) {
        Unit body = pet.asUnit();
        int spell = spellOn(e, p, body);
        if (p.channeling && p.steers(body.guid)) {
            e.cancelChannel(p, Procs.wire(p));
        } else if (spell != 0) {
            AuraRemoval.drop(e, body, spell, Procs.wire(p));
        }
        p.uncharm(body);
    }

    /** The spell with which {@code p} controls {@code body}, 0 when it does not. */
    public static int spellOn(SpellEngine e, Player p, Unit body) {
        return body.auras.stream().filter(a -> a.casterGuid() == p.guid).map(Unit.Aura::spellId)
                .filter(id -> e.info(id) != null && charms(e.info(id))).findFirst().orElse(0);
    }

    private static boolean charms(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA && (sp.aura() == AuraEngine.SPELL_AURA_MOD_CHARM
                || sp.aura() == AuraEngine.SPELL_AURA_MOD_POSSESS);
    }

    private static boolean callsPet(SpellEngine e, SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_SUMMON_PET || sp.effect() == SpellEngine.EFFECT_TAME_CREATURE
                || sp.effect() == SpellEngine.EFFECT_SUMMON
                        && e.rules.summons.kind(sp.id(), sp.misc()) == SummonProperties.Kind.PET;
    }
}
