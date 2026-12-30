package org.tbc.world.spell;

import org.tbc.world.Deviation;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The paladin's Judgement: it finds the seal, and casts the judgement that belongs to it (CMaNGOS spell_judgement,
 * 20271). The seal's third effect names that spell. The seal stays afterwards; that is meant so on this server, see
 * {@code Deviation.LASTING_SEALS}.
 *
 * <p>Changes when: a seal gets another judgement, or judging costs or leaves something else.
 * <p>Works with: {@code DummyEffects} (calls it), {@link JudgementAuras} (judgements that stay on the enemy),
 * {@link AuraRemoval} (the seal, when it does not last), {@link ItemProcs} (items that answer a judgement),
 * {@code CompanionBehavior} (a companion that judges).
 */
public final class Judgement {
    public static final int SPELL = 20271;
    /** SpellAuraDefines.h AURA_STATE_JUDGEMENT. Seals set this; the client greys Judgement without it. */
    public static final int AURA_STATE_JUDGEMENT = 5;
    /** Unit::ModifyAuraState uses 1 << (state - 1) in UNIT_FIELD_AURASTATE. */
    public static final int AURA_STATE_JUDGEMENT_FLAG = 1 << (AURA_STATE_JUDGEMENT - 1);
    /** Trainer template spell. CMaNGOS teaches this instead of 20271; the client shows a blank tip. */
    public static final int TRAINER_SPELL = 10321;

    private static final int JUDGEMENT_OF_BLOOD = 31898;
    private static final int JUDGEMENT_OF_VENGEANCE = 31804;

    /**
     * Active seal → judgement spell. SoR → Judgement of Righteousness (school damage).
     * SoC → Judgement of the Crusader (holy damage-taken aura). Ids from spell_template EffectBasePoints3+1.
     */
    private static final Map<Integer, Integer> SEAL_TO_JUDGEMENT = Map.ofEntries(
            Map.entry(20154, 20187),
            Map.entry(21084, 20187),
            Map.entry(20287, 20280),
            Map.entry(20288, 20281),
            Map.entry(20289, 20282),
            Map.entry(20290, 20283),
            Map.entry(20291, 20284),
            Map.entry(20292, 20285),
            Map.entry(20293, 20286),
            Map.entry(27155, 27157),
            Map.entry(21082, 21183),
            // Seal of Command: spell_template goes through a dummy (20425 ...) to these damage spells.
            Map.entry(20375, 20467),
            Map.entry(20915, 20963),
            Map.entry(20918, 20964),
            Map.entry(20919, 20965),
            Map.entry(20920, 20966),
            Map.entry(27170, 27171),
            Map.entry(20162, 20188),
            Map.entry(20305, 20300),
            Map.entry(20306, 20301),
            Map.entry(20307, 20302),
            Map.entry(20308, 20303),
            Map.entry(27158, 27159),
            // Justice, Light and Wisdom.
            Map.entry(20164, 20184),
            Map.entry(31895, 31896),
            Map.entry(20165, 20185),
            Map.entry(20347, 20344),
            Map.entry(20348, 20345),
            Map.entry(20349, 20346),
            Map.entry(27160, 27162),
            Map.entry(20166, 20186),
            Map.entry(20356, 20354),
            Map.entry(20357, 20355),
            Map.entry(27166, 27164),
            // Blood (Blood Elf and the version of the quest) and Vengeance.
            Map.entry(31892, JUDGEMENT_OF_BLOOD),
            Map.entry(38008, JUDGEMENT_OF_BLOOD),
            Map.entry(31801, JUDGEMENT_OF_VENGEANCE));

    private static final int BLOOD_COSTS = 32220;
    private static final int BLOOD_PERCENT = 33;
    private static final Set<Integer> JUDGEMENT_OF_COMMAND = Set.of(20467, 20963, 20964, 20965, 20966, 27171);

    private Judgement() {}

    /** JudgementOfCommand::OnEffectExecute: half the base damage unless the target is stunned. */
    private static SpellEngine.SpellInfo halved(SpellEngine.SpellInfo sp) {
        return new SpellEngine.SpellInfo(sp.id(), sp.effect(), sp.aura(), sp.school(), sp.mana(),
                sp.minDmg() / 2, sp.maxDmg() / 2, sp.maxRange(), sp.misc(), sp.equippedItemClass())
                .withBonusScaling(sp.bonusCoefficient(), sp.attackPowerCoefficient(), sp.maxLevel(), sp.spellLevel());
    }

    public static boolean isJudgement(int spellId) {
        return spellId == SPELL || spellId == TRAINER_SPELL;
    }

    static Set<Integer> seals() {
        return SEAL_TO_JUDGEMENT.keySet();
    }

    public static boolean isSeal(int spellId) {
        return SEAL_TO_JUDGEMENT.containsKey(spellId);
    }

    public static boolean hasSeal(Unit unit) {
        if (unit == null) {
            return false;
        }
        for (Unit.Aura aura : unit.auras) {
            if (isSeal(aura.spellId())) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS SpellAuraHolder: a seal raises AURA_STATE_JUDGEMENT; the last seal clears it. */
    public static void refreshSealAuraState(Unit unit) {
        if (unit == null) {
            return;
        }
        int cur = unit.getInt(UpdateFields.UNIT_FIELD_AURASTATE);
        if (hasSeal(unit)) {
            unit.setInt(UpdateFields.UNIT_FIELD_AURASTATE, cur | AURA_STATE_JUDGEMENT_FLAG);
        } else {
            unit.setInt(UpdateFields.UNIT_FIELD_AURASTATE, cur & ~AURA_STATE_JUDGEMENT_FLAG);
        }
    }

    /**
     * 10321 is a self-cast learn spell. The stock client aims 20271 at an enemy.
     * Spell buttons keep type 0; other button types stay as they are.
     */
    public static void replaceTrainerSpell(Player player) {
        if (!player.spells.contains(TRAINER_SPELL)) {
            return;
        }
        player.spells.remove(Integer.valueOf(TRAINER_SPELL));
        if (!player.spells.contains(SPELL)) {
            player.spells.add(SPELL);
        }
        for (int i = 0; i < player.actionButtons.length; i++) {
            int packed = player.actionButtons[i];
            if ((packed & 0xFFFFFF) == TRAINER_SPELL && (packed >>> 24) == 0) {
                player.actionButtons[i] = SPELL;
            }
        }
    }

    /** Apply the judgement spell while a seal aura is up. 0 when none is up. */
    public static int apply(SpellEngine engine, Unit caster, Unit target) {
        return apply(engine, caster, target, 0L);
    }

    public static int apply(SpellEngine engine, Unit caster, Unit target, long nowMs) {
        if (engine == null || caster == null || target == null) {
            return 0;
        }
        int seal = sealOf(caster);
        SpellEngine.SpellInfo judgement = seal == 0 ? null : engine.info(SEAL_TO_JUDGEMENT.get(seal));
        if (judgement == null) {
            return 0;
        }
        int done = judge(engine, caster, target, judgement, seal, nowMs);
        ItemProcs.judged(engine, caster, target, nowMs);
        if (caster instanceof Player p && p.session != null) {
            spend(engine, caster, p.session::send);
        }
        return done;
    }

    /** In 2.4.3 the judged seal is gone; here it stays: {@link Deviation#LASTING_SEALS}. */
    public static void spend(SpellEngine engine, Unit caster, BiConsumer<Integer, byte[]> send) {
        int seal = Deviation.LASTING_SEALS.on() ? 0 : sealOf(caster);
        if (seal != 0) {
            AuraRemoval.drop(engine, caster, seal, send);
        }
    }

    private static int sealOf(Unit caster) {
        return caster.auras.stream().mapToInt(Unit.Aura::spellId).filter(Judgement::isSeal).findFirst().orElse(0);
    }

    /** The spell that the client names in the combat log: for Judgement the one that belongs to the seal. */
    public static SpellEngine.SpellInfo named(SpellEngine engine, Unit caster, SpellEngine.SpellInfo sp) {
        int seal = isJudgement(sp.id()) ? sealOf(caster) : 0;
        SpellEngine.SpellInfo judged = seal == 0 ? null : engine.info(SEAL_TO_JUDGEMENT.get(seal));
        return judged == null ? sp : judged;
    }

    private static int judge(SpellEngine engine, Unit caster, Unit target, SpellEngine.SpellInfo judgement, int seal,
            long nowMs) {
        int judged = judgement.id();
        if (engine.rules.triggered.shown()) {
            // A cast of its own: it is named, rolls and sets off talents under its own id.
            JudgementAuras.sanctified(engine, caster, engine.info(seal), nowMs);
            SpellEngine.SpellInfo worth = weighed(caster, target, judgement);
            return worth == null ? 0 : engine.rules.triggered.cast(engine, caster, target, worth, nowMs);
        }
        if (engine.rules.resists.whole(engine, caster, target, judgement)) {
            if (engine.effectSend != null) {
                engine.effectSend.accept(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(caster.guid, target.guid, judged, nowMs,
                        SpellCastTargets.unit(target.guid), SpellEngine.SPELL_MISS_RESIST));
            }
            return 0;
        }
        JudgementAuras.sanctified(engine, caster, engine.info(seal), nowMs);
        if (judgement.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            SpellEngine.SpellInfo worth = weighed(caster, target, judgement);
            if (worth == null) {
                return 0;
            }
            int dealt = DirectDamage.deal(engine, caster, target, worth);
            landed(engine, caster, judged, dealt, nowMs);
            return dealt;
        }
        if (judgement.effect() == SpellEngine.EFFECT_APPLY_AURA) {
            int done = AuraLanding.land(engine, caster, target, judgement, nowMs);
            int debuff = judged;
            target.auras.stream().filter(a -> a.spellId() == debuff && engine.effectSend != null).findFirst()
                    .ifPresent(a -> AuraSlots.sendApply(target, caster, a.spellId(), a.durationMs(), a.durationMs(),
                            engine.effectSend));
            return done;
        }
        return 0;
    }

    /** What the state of the target makes of the damage. Null: nothing to judge. */
    private static SpellEngine.SpellInfo weighed(Unit caster, Unit target, SpellEngine.SpellInfo judgement) {
        if (JUDGEMENT_OF_COMMAND.contains(judgement.id())
                && (target.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_STUNNED) == 0) {
            return halved(judgement);
        }
        return judgement.id() == JUDGEMENT_OF_VENGEANCE ? JudgementAuras.vengeance(caster, target, judgement) : judgement;
    }

    /** JudgementOfBloodSelfDamage. */
    static void landed(SpellEngine engine, Unit caster, int spell, int dealt, long nowMs) {
        if (spell == JUDGEMENT_OF_BLOOD) {
            recoil(engine, caster, BLOOD_COSTS, dealt * BLOOD_PERCENT / 100, engine.effectMap, nowMs);
        }
    }

    /** Seal of Blood and its judgement hurt the paladin for a part of what they do. */
    static void recoil(SpellEngine engine, Unit caster, int spell, int damage, org.tbc.world.map.GameMap map, long nowMs) {
        if (damage > 0 && engine.info(spell) != null && Procs.character(caster) != null
                && !(caster instanceof Player p && p.session == null)) {
            engine.rules.enchants.land(engine, caster, map, caster, TriggeredSpells.exactly(engine.info(spell), damage), nowMs,
                    Procs.wire(caster));
        }
    }
}
