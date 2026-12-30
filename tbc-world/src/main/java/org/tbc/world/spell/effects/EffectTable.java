package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_BIND_SIGHT;
import static org.tbc.world.spell.SpellEngine.EFFECT_CALL_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_CREATE_HOUSE;
import static org.tbc.world.spell.SpellEngine.EFFECT_DEFENSE;
import static org.tbc.world.spell.SpellEngine.EFFECT_DETECT;
import static org.tbc.world.spell.SpellEngine.EFFECT_DODGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_EVADE;
import static org.tbc.world.spell.SpellEngine.EFFECT_LANGUAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_PULL;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKILL;
import static org.tbc.world.spell.SpellEngine.EFFECT_SPELL_DEFENSE;
import static org.tbc.world.spell.SpellEngine.EFFECT_STEALTH;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRADE_SKILL;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Effect id → {@link EffectHandler}. Families register themselves in {@link #standard()}. */
public final class EffectTable {
    /**
     * CMaNGOS EffectEmpty / EffectNULL / commented-out bodies — marker or client inform; no server mutation.
     * TRADE_SKILL / SKILL / WEAPON / DEFENSE: the skill line owns the value, not these effects.
     * CALL_PET 23498 is NULL; the hunter's Call Pet 883 is SUMMON_PET.
     * BIND_SIGHT (Gnome Car Camera 6955) is NULL; farsight is ADD_FARSIGHT 72.
     * PULL (Distract Move 15051) is DEBUG_LOG only in CMaNGOS (TODO pull toward distract center).
     * STEALTH (Base Stealth 2426) / DETECT (Detect 3050) are EffectUnused; the MOD_STEALTH /
     * MOD_STEALTH_DETECT auras own that state. CREATE_HOUSE (Create House (TEST) 6757) is EffectUnused.
     */
    private static final Set<Integer> NO_OP_EFFECTS = Set.of(
            EFFECT_LANGUAGE, EFFECT_DODGE, EFFECT_TRADE_SKILL, EFFECT_SKILL, EFFECT_WEAPON, EFFECT_DEFENSE,
            EFFECT_EVADE, EFFECT_CALL_PET, EFFECT_PULL, EFFECT_SPELL_DEFENSE, EFFECT_BIND_SIGHT, EFFECT_STEALTH,
            EFFECT_DETECT, EFFECT_CREATE_HOUSE);

    private static final EffectTable STANDARD = standard();

    private final Map<Integer, EffectHandler> handlers = new HashMap<>();

    /** Every family that SpellEngine.apply dispatches through. */
    public static EffectTable standard() {
        EffectTable t = new EffectTable();
        MovementEffects.register(t);
        ItemEffects.register(t);
        LootEffects.register(t);
        PetEffects.register(t);
        SummonEffects.register(t);
        PlayerEffects.register(t);
        LearningEffects.register(t);
        UnitEffects.register(t);
        ThreatEffects.register(t);
        TriggerEffects.register(t);
        CombatEffects.register(t);
        AuraEffects.register(t);
        DummyEffects.register(t);
        return t;
    }

    public void register(int effect, EffectHandler handler) {
        if (handlers.putIfAbsent(effect, handler) != null) {
            throw new IllegalStateException("effect " + effect + " registered twice");
        }
    }

    /** Handler for {@code effect}, or {@code null} when the server does nothing for it. */
    public EffectHandler get(int effect) {
        return handlers.get(effect);
    }

    public Set<Integer> effects() {
        return Collections.unmodifiableSet(handlers.keySet());
    }

    /** Marks something for the client or the class trainer; the server has nothing to do for it. */
    public static boolean doesNothing(int effect) {
        return NO_OP_EFFECTS.contains(effect);
    }

    /** Whether the server knows what to do for {@code effect}, even if that is nothing. */
    public static boolean known(int effect) {
        return doesNothing(effect) || STANDARD.get(effect) != null;
    }
}
