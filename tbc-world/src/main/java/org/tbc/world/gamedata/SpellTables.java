package org.tbc.world.gamedata;

import java.util.List;

/**
 * What the game data says about spells beside the spells themselves: ranks, threat, places, groups.
 *
 * <p>Changes when: a rule needs another list, or something more of a row.
 * <p>Works with: {@link SpellTablesReader} (fills it).
 */
public record SpellTables(List<Rank> ranks, List<Affected> affected, List<Threat> threats, List<Taught> taught,
                          List<Place> places, List<Cone> cones, List<Named> named, List<PetAura> petAuras,
                          List<ProcEvent> procEvents, List<EnchantProc> enchantProcs, List<AreaAura> areaAuras,
                          List<Grouped> groups) {

    /** {@code first} is the spell of rank 1; {@code required} is another spell that somebody must know first. */
    public record Rank(int spell, int previous, int first, int rank, int required) {
    }

    /** The spells that effect {@code effect} of a talent changes; effects count from 0. */
    public record Affected(int talent, int effect, long spells) {
    }

    public record Threat(int spell, int flat, float multiplier, float perAttackPower) {
    }

    /** Who learns {@code spell} also learns {@code also}. */
    public record Taught(int spell, int also) {
    }

    /** Where a teleport ends. */
    public record Place(int spell, int map, float x, float y, float z, float facing) {
    }

    public record Cone(int spell, int degrees) {
    }

    /** A spell that only works on, or at, the creature or object {@code target}. */
    public record Named(int spell, int type, int target, int notForEffects) {
    }

    /** What a talent of the owner gives to a pet of the kind {@code pet}; 0 is every kind. */
    public record PetAura(int spell, int pet, int aura) {
    }

    /** When a talent or trinket answers a blow, where that differs from the spell itself. */
    public record ProcEvent(int spell, int schools, int family, List<Long> masks, int flags, int outcomes,
                            float perMinute, float chance, int cooldownSeconds) {
    }

    public record EnchantProc(int enchant, float perMinute) {
    }

    /** An aura that belongs to an area, for whom the condition and the quests allow it. */
    public record AreaAura(int spell, int area, int condition, int questStart, boolean questStartActive, int questEnd,
                           int races, int gender, int needsAura, boolean castsItself) {
    }

    /** {@code rule} says which spells of one group exclude each other. */
    public record Grouped(int group, int rule, int spell) {
    }
}
