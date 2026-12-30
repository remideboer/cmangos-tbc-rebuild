package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.UnitEffects;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * What a druid form, a warrior stance or Ghost Wolf changes besides its buttons (CMaNGOS HandleAuraModShapeshift and
 * HandleShapeshiftBoosts): the model, energy or rage, the claws, and the passive spells of the form.
 *
 * <p>Changes when: a form or stance has to do something else.
 * <p>Works with: {@link SpellRules} (holds it), {@link AuraRemoval} (leaves the other forms), {@link TalentAuras} and
 * {@link SpellWatchers} (talents for a form), {@code CompanionSheet} (forms of a companion),
 * {@link ClasslessCharacterPolicy} (a Hero in a form).
 */
public final class Forms {
    private static final Logger log = LoggerFactory.getLogger(Forms.class);
    private static final int SPIRIT = 4;
    private static final int FLAGS = 19;
    /** SpellShapeshiftForm.dbc m_flags: spells work as without a form. */
    private static final int LIKE_NORMAL = 1;
    /** SpellShapeshiftForm.dbc m_flags: SHAPESHIFT_FLAG_CAN_NPC_INTERACT. */
    private static final int TALKS = 8;
    private static final int ATTACK_SPEED = 22;
    private static final int MODEL = 23;

    private static final Map<Integer, List<Integer>> PASSIVES = Map.ofEntries(
            Map.entry(Unit.FORM_CAT, List.of(3025)), Map.entry(Unit.FORM_TREE, List.of(5420)),
            Map.entry(Unit.FORM_TRAVEL, List.of(5419)), Map.entry(Unit.FORM_AQUA, List.of(5421)),
            Map.entry(Unit.FORM_BEAR, List.of(1178, 21178)), Map.entry(Unit.FORM_DIREBEAR, List.of(9635, 21178)),
            Map.entry(Unit.FORM_BATTLESTANCE, List.of(21156)), Map.entry(Unit.FORM_DEFENSIVESTANCE, List.of(7376)),
            Map.entry(Unit.FORM_BERSERKERSTANCE, List.of(7381)), Map.entry(Unit.FORM_MOONKIN, List.of(24905)),
            Map.entry(Unit.FORM_FLIGHT, List.of(33948, 34764)),
            Map.entry(Unit.FORM_FLIGHT_EPIC, List.of(40122, 40121)));
    private static final Set<Integer> BEARS = Set.of(Unit.FORM_BEAR, Unit.FORM_DIREBEAR);
    private static final Set<Integer> STANCES = Set.of(Unit.FORM_BATTLESTANCE, Unit.FORM_DEFENSIVESTANCE,
            Unit.FORM_BERSERKERSTANCE);
    /** Changing into one of these frees the druid from roots and snares. */
    private static final Set<Integer> SLIPS_AWAY = Set.of(Unit.FORM_CAT, Unit.FORM_TREE, Unit.FORM_TRAVEL,
            Unit.FORM_AQUA, Unit.FORM_BEAR, Unit.FORM_DIREBEAR, Unit.FORM_FLIGHT, Unit.FORM_FLIGHT_EPIC,
            Unit.FORM_MOONKIN);
    /** MECHANIC_NOT_REMOVED_BY_SHAPESHIFT, bit n-1 for mechanic n. */
    private static final int HOLDS_ANY_SHAPE = mask(1, 2, 5, 8, 12, 13, 18, 20, 23, 24, 27, 30);
    private static final int NOGGENFOGGER = 16591;

    private static final int HEART_OF_THE_WILD_BEAR = 24899;
    private static final int HEART_OF_THE_WILD_CAT = 24900;
    private static final List<Integer> HEART_OF_THE_WILD = List.of(24894, 17006, 17005, 17004, 17003);
    private static final List<Integer> PREDATORY_STRIKES = List.of(16975, 16974, 16972);
    private static final Set<Integer> ATTACK_POWER_OF_FORMS = Set.of(1178, 3025, 9635, 24905);
    private static final int LEADER_OF_THE_PACK = 17007;
    private static final int LEADER_OF_THE_PACK_AURA = 24932;
    private static final int TREE_OF_LIFE_AURA = 34123;
    /** Idol of the Raven Goddess. */
    private static final int RAVEN_GODDESS = 39926;
    private static final int RAVEN_GODDESS_HEALING = 44;
    private static final int TRACK_HUMANOIDS = 5225;
    private static final List<Integer> OTHER_TRACKING = List.of(2383, 2580);
    /** Best rank first, with the chance on energy or rage. */
    private static final List<Integer> FUROR = List.of(17061, 17060, 17059, 17058, 17056);
    private static final int FUROR_RAGE = 17057;
    private static final int FUROR_ENERGY = 17099;
    /** Tactical Mastery and Stance Mastery: the rage a warrior takes to another stance. */
    private static final Set<Integer> KEEPS_RAGE = Set.of(12295, 12676, 12677, 12678);

    /** {@code attackMs} 0: the weapons in the hands count. */
    public record Form(int attackMs, int model) {
    }

    private static final Form PLAIN = new Form(0, 0);
    private final Map<Integer, Form> forms = new HashMap<>();
    /** Model of the file, then the race. */
    private final Map<Integer, Map<Integer, Integer>> racial = new HashMap<>();
    private final Set<Integer> bound = new HashSet<>();
    private final Set<Integer> mute = new HashSet<>();

    public void put(int form, Form about) {
        forms.put(form, about);
    }

    /** Nobody can talk to an NPC in this form. */
    public void mute(int form) {
        mute.add(form);
    }

    public boolean talks(int form) {
        return !mute.contains(form);
    }

    /** The horde has models of its own. */
    public void putRacial(int model, int raceMask, int own) {
        for (int race = 1; race <= Integer.SIZE; race++) {
            if ((raceMask & 1 << race - 1) != 0) {
                racial.computeIfAbsent(model, k -> new HashMap<>()).put(race, own);
            }
        }
    }

    /** A buff that its caster loses with the form it was cast in, such as Tiger's Fury. */
    public void bind(int spell) {
        bound.add(spell);
    }

    /** Without the file a form keeps the shape and the weapon of the player. */
    public void load(Path dataDir, CastPosture posture) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve("SpellShapeshiftForm.dbc");
        if (file == null || !Files.isRegularFile(file)) {
            log.warn("SpellShapeshiftForm.dbc not found: druids keep their own shape in every form");
            return;
        }
        try {
            for (int[] row : DbcFile.load(file).records) {
                put(row[0], new Form(row[ATTACK_SPEED], row[MODEL]));
                if ((row[FLAGS] & LIKE_NORMAL) != 0) {
                    posture.likeNormal(row[0]);
                }
                if ((row[FLAGS] & (LIKE_NORMAL | TALKS)) == 0) {
                    mute(row[0]);
                }
            }
        } catch (Exception e) {
            log.warn("SpellShapeshiftForm.dbc not loaded: {}", e.getMessage());
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT modelid, racemask, modelid_racial FROM creature_model_race "
                    + "WHERE modelid_racial <> 0")) {
                while (rs.next()) {
                    putRacial(rs.getInt(1), rs.getInt(2), rs.getInt(3));
                }
            }
            // IsRemovedOnShapeshiftLost: not a debuff, not passive in any shape, not one that outlasts the form.
            try (ResultSet rs = st.executeQuery("SELECT Id FROM spell_template WHERE (Attributes & 0x04000000) = 0 "
                    + "AND ((Stances <> 0 AND (AttributesEx2 & 0x80000) = 0 AND (Attributes & 0x10000) = 0) "
                    + "OR Id IN (11327, 11329, 26888))")) {
                while (rs.next()) {
                    bind(rs.getInt(1));
                }
            }
        } catch (SQLException e) {
            log.warn("models and buffs of forms not loaded: {}", e.getMessage());
        }
    }

    /** The passive spells of the form of {@code p}, and the talents that only work through a form. */
    static List<Integer> passives(Player p) {
        int form = p.shapeshiftForm();
        List<Integer> all = new ArrayList<>(PASSIVES.getOrDefault(form, List.of()));
        if (heart(p) != 0 && (form == Unit.FORM_CAT || BEARS.contains(form))) {
            all.add(form == Unit.FORM_CAT ? HEART_OF_THE_WILD_CAT : HEART_OF_THE_WILD_BEAR);
        }
        return all;
    }

    static boolean isHeartOfTheWild(int spell) {
        return spell == HEART_OF_THE_WILD_BEAR || spell == HEART_OF_THE_WILD_CAT;
    }

    /** Heart of the Wild gives a bear its intellect bonus as stamina, and a cat half of it as attack power. */
    static int heartOfTheWild(SpellEngine e, Player p, int spell) {
        SpellInfo talent = e.catalog.info(heart(p));
        int percent = talent == null ? 0 : TriggeredSpells.worth(talent);
        return spell == HEART_OF_THE_WILD_CAT ? percent / 2 : percent;
    }

    /** Predatory Strikes adds a part of the level to the attack power of an animal or a moonkin. */
    static SpellInfo predatory(SpellEngine e, Player p, SpellInfo sp) {
        SpellInfo talent = !ATTACK_POWER_OF_FORMS.contains(sp.id()) || sp.aura() != AuraEngine.SPELL_AURA_MOD_ATTACK_POWER
                ? null : e.catalog.info(best(PREDATORY_STRIKES, p));
        return talent == null ? sp : TriggeredSpells.exactly(sp, (sp.minDmg() + sp.maxDmg()) / 2
                + p.level * TriggeredSpells.worth(talent) / 100);
    }

    private static int heart(Player p) {
        return best(HEART_OF_THE_WILD, p);
    }

    /** Before the new form is on: the old one ends, and an animal slips out of roots and snares. */
    void change(SpellEngine e, Unit target, SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        int rage = target.getInt(UpdateFields.UNIT_FIELD_POWER2);
        AuraRemoval.leaveOtherForms(e, target, sp.id(), send);
        Player p = target.holder();
        if (p == null) {
            return;
        }
        int form = sp.misc();
        if (STANCES.contains(form) && !ClasslessCharacterPolicy.isClassless(p)) {
            p.rageGains.setRage(Math.min(rage, keptRage(e, p)));
            target.setInt(UpdateFields.UNIT_FIELD_POWER2, p.rageGains.rage());
        }
        boolean slips = SLIPS_AWAY.contains(form);
        for (Unit.Aura a : List.copyOf(target.auras)) {
            if (slips && a.spellId() == NOGGENFOGGER
                    || (slips || form == Unit.FORM_GHOSTWOLF) && gives(e, a, AuraEngine.SPELL_AURA_WATER_WALK)) {
                AuraRemoval.drop(e, target, a.spellId(), send);
            }
        }
        if (slips) {
            slipAway(e, target, send);
        }
    }

    /** Out of roots and snares. */
    static void slipAway(SpellEngine e, Unit p, BiConsumer<Integer, byte[]> send) {
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (gives(e, a, AuraEngine.SPELL_AURA_MOD_ROOT) || snares(e, a)) {
                AuraRemoval.drop(e, p, a.spellId(), send);
            }
        }
    }

    private static int keptRage(SpellEngine e, Player p) {
        return p.spells.stream().filter(KEEPS_RAGE::contains).map(e.catalog::info).filter(Objects::nonNull)
                .mapToInt(talent -> TriggeredSpells.worth(talent) * 10).sum();
    }

    /** A snare without a mechanic, or a daze, stays. */
    private static boolean snares(SpellEngine e, Unit.Aura a) {
        return gives(e, a, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED) && e.rules.immunity.has(a.spellId(), -1)
                && !e.rules.immunity.has(a.spellId(), HOLDS_ANY_SHAPE);
    }

    static boolean gives(SpellEngine e, Unit.Aura a, int aura) {
        SpellInfo first = e.catalog.info(a.spellId());
        List<SpellInfo> extras = e.catalog.extraEffectsOf(a.spellId());
        return first != null && first.aura() == aura
                || extras != null && extras.stream().anyMatch(x -> x.aura() == aura);
    }

    /** The form is on; {@code cast} is false at login. The character of a companion follows in {@link #follow}. */
    void enter(SpellEngine e, Unit target, boolean cast) {
        if (target instanceof Player p) {
            wear(e, p, p, cast);
        } else if (target instanceof Creature body) {
            body.justShifted = cast;
        }
    }

    /**
     * Brings the character of a companion in the form that its body has: the auras are on the body, the talents and the
     * claws belong to the character. True when that was another one.
     */
    public boolean follow(SpellEngine e, Player p, Creature body, BiConsumer<Integer, byte[]> send) {
        int form = body.shapeshiftForm();
        if (form == p.shapeshiftForm()) {
            return false;
        }
        p.setShapeshiftForm(Unit.FORM_NONE);
        takeOff(e, p, body, send);
        if (form != Unit.FORM_NONE) {
            p.setShapeshiftForm(form);
            wear(e, p, body, body.justShifted);
        }
        body.justShifted = false;
        return true;
    }

    /** Back in the own body without an aura that ends, as before a companion is summoned. */
    public static void forget(Player p) {
        p.setShapeshiftForm(Unit.FORM_NONE);
        p.attackTimes.form(0);
        ownPower(p);
    }

    /** {@code shape} is {@code p}, or the body that stands for it. */
    private void wear(SpellEngine e, Player p, Unit shape, boolean cast) {
        int form = p.shapeshiftForm();
        Form about = forms.getOrDefault(form, PLAIN);
        int model = racial.getOrDefault(about.model(), Map.of()).getOrDefault(p.race, about.model());
        shape.looks.showForm(model);
        p.attackTimes.form(about.attackMs());
        p.weaponPower.updateWeaponDamage();
        boolean cat = form == Unit.FORM_CAT;
        boolean bear = BEARS.contains(form);
        if ((cat || bear) && !ClasslessCharacterPolicy.isClassless(p)) {
            p.usePower(cat ? Player.POWER_ENERGY : Player.POWER_RAGE);
        }
        e.rules.passives.refresh(e, p);
        if (cat || bear) {
            if (cast) {
                furor(e, p, cat);
            }
            if (p.spells.contains(LEADER_OF_THE_PACK)) {
                aura(e, shape, LEADER_OF_THE_PACK_AURA, 0);
            }
        }
        if (cast && cat && shape == p && p.spells.contains(TRACK_HUMANOIDS) && OTHER_TRACKING.stream().noneMatch(p::hasAura)) {
            aura(e, p, TRACK_HUMANOIDS, 0);
        }
        if (form == Unit.FORM_TREE) {
            aura(e, shape, TREE_OF_LIFE_AURA, p.statWorth(SPIRIT) / 4
                    + (p.gear.spells.contains(RAVEN_GODDESS) ? RAVEN_GODDESS_HEALING : 0));
        }
    }

    private static void aura(SpellEngine e, Unit unit, int spell, int amount) {
        SpellInfo sp = e.catalog.info(spell);
        if (sp != null) {
            TriggeredSpells.land(e, unit, unit, TriggeredSpells.worth(sp, amount), 0L);
            if (unit instanceof Player p && p.session != null) {
                p.auras.stream().filter(a -> a.spellId() == spell).findFirst().ifPresent(a ->
                        AuraSlots.sendApply(p, spell, a.durationMs(), p.session::send));
            }
        }
    }

    private static void furor(SpellEngine e, Player p, boolean cat) {
        SpellInfo talent = e.catalog.info(best(FUROR, p));
        SpellInfo gift = e.catalog.info(cat ? FUROR_ENERGY : FUROR_RAGE);
        if (talent == null || gift == null || e.missRoll.getAsDouble() * 100 > TriggeredSpells.worth(talent)) {
            return;
        }
        int power = cat ? Player.POWER_ENERGY : Player.POWER_RAGE;
        UnitEffects.energize(p, TriggeredSpells.worth(gift), power);
        if (p.session != null) {
            p.session.send(Opcodes.SMSG_SPELLENERGIZELOG, SpellCastPackets.encodeEnergizeLog(p.guid, p.guid, gift.id(),
                    power, TriggeredSpells.worth(gift)));
        }
    }

    /** The form is off: its caster is back in the own shape, without what belonged to the form. */
    void leave(SpellEngine e, Unit target) {
        if (target instanceof Player p) {
            takeOff(e, p, p, p.session == null ? null : p.session::send);
        }
    }

    private void takeOff(SpellEngine e, Player p, Unit shape, BiConsumer<Integer, byte[]> send) {
        shape.looks.showForm(0);
        p.attackTimes.form(0);
        p.weaponPower.updateWeaponDamage();
        ownPower(p);
        for (Unit.Aura a : List.copyOf(shape.auras)) {
            if (bound.contains(a.spellId()) && a.casterGuid() == shape.guid) {
                AuraRemoval.drop(e, shape, a.spellId(), send);
            }
        }
        e.rules.passives.refresh(e, p);
    }

    private static void ownPower(Player p) {
        if (p.clazz == Player.CLASS_DRUID) {
            p.usePower(Player.POWER_MANA);
        }
    }

    private static int best(List<Integer> ranks, Player p) {
        return ranks.stream().filter(p.spells::contains).findFirst().orElse(0);
    }

    private static int mask(int... mechanics) {
        int mask = 0;
        for (int mechanic : mechanics) {
            mask |= 1 << mechanic - 1;
        }
        return mask;
    }

    /**
     * Player::_LoadAuras: warrior without SPELL_AURA_MOD_SHAPESHIFT casts SPELL_ID_PASSIVE_BATTLE_STANCE 2457.
     * Heroes who learned 2457 from quest 90001 also get the form (class stays CLASS_CLASSLESS).
     * nowMs 0 so the holder is permanent (stance lasts until another shapeshift).
     */
    public static void startInBattleStance(SpellEngine e, Player p) {
        if (p == null || p.shapeshiftForm() != Unit.FORM_NONE) {
            return;
        }
        boolean warrior = p.clazz == Player.CLASS_WARRIOR;
        boolean knowsStance = p.spells.contains(SpellEngine.SPELL_BATTLE_STANCE);
        if (!warrior && !knowsStance) {
            return;
        }
        if (!knowsStance) {
            p.spells.add(SpellEngine.SPELL_BATTLE_STANCE);
        }
        e.apply(p, p, e.catalog.info(SpellEngine.SPELL_BATTLE_STANCE), 0L);
    }
}
