package org.tbc.world.spell;

import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Set;

/**
 * Spell::EffectSummonType for a player: a pet with a bar for a while (Water Elemental, Shadowfiend, Infernal),
 * guardians that fight on their own (treants, elementals, dragonlings), a small pet that only follows, or a creature
 * that minds its own business. What they do then is in {@code world.PlayerGuardians}.
 *
 * <p>Changes when: a summoning spell brings something else, or for another time.
 * <p>Works with: {@link SummonProperties} (which kind it is), {@link PetBodies} (puts it on the map),
 * {@code PlayerGuardians} and {@code StockPets} (its behaviour), {@link HunterTame} (sends the present pet away
 * first).
 */
public final class PlayerSummons {
    public static final int INFERNAL = 89;
    public static final int WATER_ELEMENTAL = 510;
    public static final int TREANT = 1964;
    public static final int EARTH_ELEMENTAL = 15352;
    public static final int FIRE_ELEMENTAL = 15438;
    public static final int SHADOWFIEND = 19668;
    public static final Set<Integer> SNAKES = Set.of(19833, 19921);
    /** Once this is over an Infernal obeys nobody: the duration of the Enslave Demon that comes with it. */
    private static final int INFERNAL_OBEYS_MS = 300_000;
    private static final int REACT_PASSIVE = 0;
    private static final int REACT_AGGRESSIVE = 2;
    private static final int MOST = 10;
    private static final float DISTANCE = 2f;
    private static final int SPELL_FAILED_ALREADY_HAVE_SUMMON = 0x06;

    private PlayerSummons() {
    }

    /** False when the engine does not know what {@code sp} brings. */
    static boolean summon(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        GameMap map = e.effectMap;
        ObjectMgr mgr = e.wiring().objectMgr();
        CreatureTemplate t = map == null || mgr == null ? null : mgr.creature(sp.misc());
        SummonProperties.Kind kind = e.rules.summons.kind(sp.id(), sp.misc());
        Player owner = caster instanceof Player p ? p
                : map == null || !(caster instanceof Creature body) ? null : PartyMembers.ownerOf(body, map);
        if (t == null || owner == null || kind == SummonProperties.Kind.UNKNOWN) {
            return false;
        }
        long until = sp.durationMs() > 0 ? nowMs + sp.durationMs() : 0;
        if (t.entry() == INFERNAL) {
            until = nowMs + INFERNAL_OBEYS_MS;
            kind = SummonProperties.Kind.PET;
        }
        switch (kind) {
            case PET -> pet(e, owner, target, t, sp, until);
            case GUARDIAN -> {
                dismiss(e, map, owner, t.entry());
                if ("EventAI".equals(t.aiName())) {
                    PetBodies.creatures(e, map, caster, sp, count(sp), true);
                } else {
                    guardians(e, map, owner, target, t, sp, until, 0);
                }
            }
            case SMALL -> small(e, map, owner, t, sp, until);
            case STANDARD -> {
                PetBodies.creatures(e, map, caster, sp, 1, true);
                Creature body = caster.lastSummon();
                body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(1, sp.minDmg()));
                body.setHealth(body.maxHealth());
            }
            default -> PetBodies.creatures(e, map, caster, sp, count(sp), false);
        }
        return true;
    }

    /** The guardian that a totem calls: it is bound to the shaman, and goes with the totem. */
    static void fromTotem(SpellEngine e, GameMap map, Player owner, Creature totem, SpellInfo sp, long nowMs) {
        CreatureTemplate t = e.wiring().objectMgr().creature(sp.misc());
        if (t != null) {
            guardians(e, map, owner, null, t, sp, sp.durationMs() > 0 ? nowMs + sp.durationMs() : 0, totem.guid);
        }
    }

    /** Spell::CheckCast: only one pet at a time. A demon gives way to an Infernal. */
    static int castError(SpellEngine e, Player p, SpellInfo sp) {
        Pet own = p.controlledPet();
        return sp.effect() == SpellEngine.EFFECT_SUMMON && own != null && own.summoned && !own.enslaved
                && e.rules.summons.kind(sp.id(), sp.misc()) == SummonProperties.Kind.PET ? SPELL_FAILED_ALREADY_HAVE_SUMMON : 0;
    }

    private static int count(SpellInfo sp) {
        return Math.min(MOST, Math.max(1, sp.minDmg()));
    }

    /** Spell::DoSummonPet. */
    private static void pet(SpellEngine e, Player owner, Unit target, CreatureTemplate t, SpellInfo sp, long until) {
        HunterTame.makeRoom(e, owner);
        Pet pet = new Pet();
        pet.entry = t.entry();
        pet.name = t.name();
        pet.untilMs = until;
        pet.summoned = true;
        owner.setOwnPet(pet);
        PetBodies.placeWarlockPet(e, owner, pet);
        settle(e, e.effectMap.creatures.get(pet.guid), sp, pet, target);
        AreaTargets.Point at = e.rules.ground.aimed();
        if (at != null) {
            move(e.effectMap, e.effectMap.creatures.get(pet.guid), at.x(), at.y(), at.z());
        }
    }

    /** Spell::DoSummonGuardian. */
    private static void guardians(SpellEngine e, GameMap map, Player owner, Unit target, CreatureTemplate t,
            SpellInfo sp, long until, long totem) {
        int count = count(sp);
        AreaTargets.Point at = e.rules.ground.aimed();
        Unit totemBody = totem == 0 ? null : map.creatures.get(totem);
        Unit middle = totemBody == null ? owner : totemBody;
        for (int i = 0; i < count; i++) {
            Pet pet = follower(owner, t, Pet.GUARDIAN_PET, until);
            pet.reactState = REACT_AGGRESSIVE;
            pet.totem = totem;
            Creature body = place(e, map, owner, pet, sp);
            double angle = owner.o + Math.PI * (i + 0.5) * 2 / count;
            move(map, body, (at == null ? middle.x : at.x()) + DISTANCE * (float) Math.cos(angle),
                    (at == null ? middle.y : at.y()) + DISTANCE * (float) Math.sin(angle), at == null ? middle.z : at.z());
            settle(e, body, sp, pet, target);
            e.wiring().visibilityUpdater().accept(body);
        }
    }

    /** Spell::DoSummonCritter: the same one again sends it away. */
    private static void small(SpellEngine e, GameMap map, Player owner, CreatureTemplate t, SpellInfo sp, long until) {
        Pet old = owner.guardians.stream().filter(g -> g.petType == Pet.MINI_PET).findFirst().orElse(null);
        if (old != null) {
            old.over = true;
            if (old.entry == t.entry()) {
                return;
            }
        }
        Pet pet = follower(owner, t, Pet.MINI_PET, until);
        pet.reactState = REACT_PASSIVE;
        Creature body = place(e, map, owner, pet, sp);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS, body.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                | Unit.UNIT_FLAG_IMMUNE_TO_PLAYER | Unit.UNIT_FLAG_IMMUNE_TO_NPC);
        body.setInt(UpdateFields.UNIT_NPC_FLAGS, t.npcFlags());
        PetBodies.beside(body, owner);
        map.reindex(body, owner.x, owner.y);
        e.wiring().visibilityUpdater().accept(body);
    }

    private static Pet follower(Player owner, CreatureTemplate t, int type, long until) {
        Pet pet = new Pet();
        pet.entry = t.entry();
        pet.name = t.name();
        pet.petType = type;
        pet.level = type == Pet.MINI_PET ? t.level() : owner.level;
        pet.untilMs = until;
        pet.summoned = true;
        owner.guardians.add(pet);
        return pet;
    }

    private static Creature place(SpellEngine e, GameMap map, Player owner, Pet pet, SpellInfo sp) {
        ObjectMgr mgr = e.wiring().objectMgr();
        Creature body = PetBodies.body(map, mgr, owner, pet);
        body.guardian = true;
        body.temporarySummon = true;
        body.setInt(UpdateFields.UNIT_CREATED_BY_SPELL, sp.id());
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS, mgr.models.unitFlags.getOrDefault(pet.entry, 0)
                | Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        if (pet.petType == Pet.GUARDIAN_PET) {
            e.rules.pets.apply(e, body, pet, owner.level);
        }
        owner.setLastSummon(body);
        return body;
    }

    /** What every one of them has, and whom it goes for at once. */
    private static void settle(SpellEngine e, Creature body, SpellInfo sp, Pet pet, Unit target) {
        body.guardian = true;
        body.setInt(UpdateFields.UNIT_CREATED_BY_SPELL, sp.id());
        e.wiring().objectMgr().models.elements.apply(body, pet.entry);
        if (target instanceof Creature foe && foe.alive() && !foe.playerControlledPet) {
            pet.victim = foe.guid;
        }
    }

    private static void move(GameMap map, Creature body, float x, float y, float z) {
        float oldX = body.x;
        float oldY = body.y;
        body.relocate(x, y, z, body.o);
        map.reindex(body, oldX, oldY);
    }

    /** The next cast of the same spell takes the place of the first. */
    private static void dismiss(SpellEngine e, GameMap map, Player owner, int entry) {
        owner.guardians.stream().filter(g -> g.entry == entry).forEach(g -> g.over = true);
    }
}
