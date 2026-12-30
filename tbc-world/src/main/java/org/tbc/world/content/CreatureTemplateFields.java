package org.tbc.world.content;

import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * creature_template fields applied at spawn that live on the unit (cMaNGOS Creature::UpdateEntry):
 * UnitFlags → UNIT_FIELD_FLAGS (runtime bits already on the unit are kept), DynamicFlags → UNIT_DYNAMIC_FLAGS
 * when none are set, ExtraFlags INVISIBLE → never shown to players.
 */
public final class CreatureTemplateFields {
    /** UnitFlags bits the server owns at runtime; kept from the live unit when the template is (re)applied. */
    public static final int RUNTIME_UNIT_FLAGS = Unit.UNIT_FLAG_IN_COMBAT | 0x00000800 /* PET_IN_COMBAT */
            | Unit.UNIT_FLAG_PLAYER_CONTROLLED | Unit.UNIT_FLAG_POSSESSED;
    /** Bits of the cMaNGOS CreatureExtraFlags enum (UNUSED2-5 and the gaps are unknown). */
    public static final int KNOWN_EXTRA_FLAGS = 0x00BBFEBF;

    private CreatureTemplateFields() {
    }

    public static void apply(Creature c, CreatureTemplate t, int unitFlags, int dynamicFlags) {
        int live = c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & RUNTIME_UNIT_FLAGS;
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, unitFlags | live);
        if (c.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS) == 0) {
            c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dynamicFlags);
        }
        c.invisible = (t.extraFlags() & Creature.CREATURE_EXTRA_FLAG_INVISIBLE) != 0;
    }

    /**
     * Respawn (Creature::SetDeathState JUST_ALIVED → ResetEntry → UpdateEntry): UnitFlags from the template again
     * (control bits kept, combat bits and SKINNABLE off), dynamic flags cleared, NPC flags and INVISIBLE from the template. Undoes
     * flag changes EventAI made during the previous life. No template: only SKINNABLE and dynamic flags reset.
     */
    public static void reapplyOnRespawn(ObjectMgr m, Creature c) {
        CreatureTemplate t = m == null || c.pet || c.temporarySummon ? null : m.creature(c.entry);
        int flags = c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if (t != null) {
            // combat bits do not survive death (CombatStop); control bits stay with the unit
            flags = m.models.unitFlags.getOrDefault(c.entry, 0)
                    | (flags & (Unit.UNIT_FLAG_PLAYER_CONTROLLED | Unit.UNIT_FLAG_POSSESSED));
            c.npcFlags = t.npcFlags();
            c.setInt(UpdateFields.UNIT_NPC_FLAGS, t.npcFlags());
            c.invisible = (t.extraFlags() & Creature.CREATURE_EXTRA_FLAG_INVISIBLE) != 0;
            // UpdateEntry → ChooseDisplayId: a new random variant on every respawn
            int display = CreatureDisplayPicker.choose(CreatureDisplayPicker.displays(t),
                    m.models.displayChances.get(c.entry), m.models.otherGender, CreatureDisplayPicker.RANDOM);
            if (display != 0) {
                c.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, display);
                c.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, display);
            }
        }
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags & ~Unit.UNIT_FLAG_SKINNABLE);
        c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, 0);
    }

    /**
     * Guardian / wild summon (Spell::DoSummonGuardian): UnitFlags = template, plus PLAYER_CONTROLLED when the
     * summoner has it; DynamicFlags and INVISIBLE from the template. Not for player pets (those keep
     * PLAYER_CONTROLLED only, Pet::Create).
     */
    public static void applySummon(ObjectMgr m, Creature summoned, Unit summoner) {
        CreatureTemplate t = m == null ? null : m.creature(summoned.entry);
        if (t == null) {
            return;
        }
        int flags = m.models.unitFlags.getOrDefault(summoned.entry, 0);
        if (summoner != null
                && (summoner.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
            flags |= Unit.UNIT_FLAG_PLAYER_CONTROLLED;
        }
        summoned.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        summoned.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, m.models.dynamicFlags.getOrDefault(summoned.entry, 0));
        summoned.invisible = (t.extraFlags() & Creature.CREATURE_EXTRA_FLAG_INVISIBLE) != 0;
    }

    /** False for ExtraFlags INVISIBLE and removed corpses: the client never gets a CREATE for them. */
    public static boolean visibleToPlayers(Creature c) {
        return c != null && !c.invisible && !c.corpseRemoved;
    }

    /** {@link #visibleTo} for creatures; other units are not affected. */
    public static boolean visibleUnit(Unit u, org.tbc.world.entity.Player viewer) {
        return !(u instanceof Creature c) || visibleTo(c, viewer);
    }

    /** Creature::IsVisibleInGridForPlayer: a GM in GM mode also sees INVISIBLE creatures (not removed corpses). */
    public static boolean visibleTo(Creature c, org.tbc.world.entity.Player viewer) {
        if (c == null || c.corpseRemoved) {
            return false;
        }
        boolean hidden = c.invisible || c.concealment.visibility() == Concealment.Visibility.GROUP_STEALTH;
        if (viewer == null) {
            return !hidden;
        }
        return c.invisible ? viewer.gmMode : alwaysSees(viewer, c) || !hidden && !c.separatedFrom(viewer);
    }

    /** Stealth and invisibility hide nothing from a GM, nor a pet or companion from its owner. */
    public static boolean alwaysSees(org.tbc.world.entity.Player viewer, Creature c) {
        return viewer.gmMode || c.masterGuid() == viewer.guid;
    }
}
