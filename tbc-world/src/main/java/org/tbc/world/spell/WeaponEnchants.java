package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Temporary weapon enchants: rogue poisons, oils. SpellItemEnchantment.dbc says which spell an enchant casts and how
 * often. Control flow from CMaNGOS Spell::EffectEnchantItemTmp, Player::CastItemCombatSpell and UpdateEnchantTime.
 */
public final class WeaponEnchants {
    private static final Logger log = LoggerFactory.getLogger(WeaponEnchants.class);
    private static final int TEMP_ENCHANTMENT_SLOT = 1;
    private static final int TYPE_COMBAT_SPELL = 1;
    private static final int DEFAULT_SECONDS = 3600;
    private static final int VISIBLE_ITEM_SIZE = 16;
    /** Columns of one enchant effect: type at 1..3, amount at 4..6, spell at 10..12. */
    private static final int EFFECTS = 3;

    /** {@code chance} in percent per landed hit. */
    public record Proc(int spellId, int chance) {
    }

    private final Map<Integer, List<Proc>> procs = new HashMap<>();
    private final Map<Integer, Integer> stackLimits = new HashMap<>();

    public void put(int enchantId, Proc... casts) {
        procs.put(enchantId, List.of(casts));
    }

    /** spell_template StackAmount. */
    public void putStackLimit(int spellId, int limit) {
        stackLimits.put(spellId, limit);
    }

    public List<Proc> of(int enchantId) {
        return procs.getOrDefault(enchantId, List.of());
    }

    public void load(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("SpellItemEnchantment.dbc");
        if (!Files.isRegularFile(file)) {
            log.warn("SpellItemEnchantment.dbc not found: poisons on weapons have no effect");
            return;
        }
        try {
            read(DbcFile.load(file));
        } catch (Exception e) {
            log.warn("SpellItemEnchantment.dbc load failed: {}", e.getMessage());
        }
    }

    void read(DbcFile dbc) {
        for (int[] row : dbc.records) {
            List<Proc> casts = new ArrayList<>();
            for (int i = 0; i < EFFECTS; i++) {
                if (row[1 + i] == TYPE_COMBAT_SPELL && row[10 + i] != 0) {
                    casts.add(new Proc(row[10 + i], row[4 + i]));
                }
            }
            if (!casts.isEmpty()) {
                procs.put(row[0], casts);
            }
        }
    }

    /** The item a player aimed this enchant at; null for every other spell. */
    static Item target(Player caster, SpellInfo sp, SpellCastTargets targets) {
        if (sp.effect() != SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY || targets.itemGuid == 0) {
            return null;
        }
        for (Item item : caster.items.values()) {
            if (UpdateBuilder.itemGuid(item) == targets.itemGuid) {
                return item.itemClass == Player.ITEM_CLASS_WEAPON ? item : null;
            }
        }
        return null;
    }

    /** The enchant of {@code sp} is on the item: start its clock and show it. Base points are the seconds. */
    public static void started(Unit caster, Item item, SpellInfo sp, long nowMs, BiConsumer<Integer, byte[]> send) {
        if (!(caster instanceof Player owner) || item == null || item.tempEnchant != sp.misc()) {
            return;
        }
        // CMaNGOS reads 0 as "no duration given"; the 8606 rows carry base points 0 plus one die.
        int seconds = sp.maxDmg() > 1 ? sp.maxDmg() : DEFAULT_SECONDS;
        item.tempEnchantMs = seconds * 1000;
        item.tempEnchantUntilMs = nowMs + item.tempEnchantMs;
        publish(owner, item, send);
        if (send != null) {
            WowBuffer b = new WowBuffer(24);
            b.putU64(UpdateBuilder.itemGuid(item));
            b.putU32(TEMP_ENCHANTMENT_SLOT);
            b.putU32(seconds);
            b.putU64(owner.guid);
            send.accept(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE, b.array());
        }
    }

    public static void clear(Player owner, Item item, BiConsumer<Integer, byte[]> send) {
        item.tempEnchant = 0;
        item.tempEnchantMs = 0;
        item.tempEnchantUntilMs = 0;
        publish(owner, item, send);
    }

    /** Player::UpdateEnchantTime. */
    public static void expire(Player owner, long nowMs) {
        for (Item item : owner.items.values()) {
            if (item.tempEnchantUntilMs != 0 && item.tempEnchantUntilMs <= nowMs) {
                clear(owner, item, owner.session == null ? null : owner.session::send);
            }
        }
    }

    /** Item fields for the tooltip and the buff timer; the worn item's visible enchant for the glow. */
    private static void publish(Player owner, Item item, BiConsumer<Integer, byte[]> send) {
        boolean worn = item.bag == 0 && item.slot < Player.EQUIPMENT_SLOT_END;
        int visible = UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + item.slot * VISIBLE_ITEM_SIZE + 1 + TEMP_ENCHANTMENT_SLOT;
        if (worn) {
            owner.setInt(visible, item.tempEnchant);
        }
        if (send == null) {
            return;
        }
        var fields = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(item, UpdateBuilder.ITEM_TEMP_ENCHANT,
                UpdateBuilder.ITEM_TEMP_ENCHANT + 1));
        send.accept(fields.opcode(), fields.payload());
        if (worn) {
            var glow = UpdateBuilder.maybeCompress(UpdateBuilder.values(owner, visible));
            send.accept(glow.opcode(), glow.payload());
        }
    }

    /** A weapon hit landed: every enchant spell of that hand rolls its own chance. */
    public void hit(SpellEngine e, Player attacker, GameMap map, Unit victim, boolean offhand, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        cast(e, attacker, map, victim, offhand, false, nowMs, send);
    }

    /** Shiv: the offhand enchant always goes off. */
    void shiv(SpellEngine e, Player attacker, GameMap map, Unit victim, long nowMs, BiConsumer<Integer, byte[]> send) {
        cast(e, attacker, map, victim, true, true, nowMs, send);
    }

    private void cast(SpellEngine e, Player attacker, GameMap map, Unit victim, boolean offhand, boolean always,
            long nowMs, BiConsumer<Integer, byte[]> send) {
        Item weapon = attacker.itemAt(0, offhand ? Player.EQUIPMENT_SLOT_OFFHAND : Player.EQUIPMENT_SLOT_MAINHAND);
        if (weapon == null) {
            return;
        }
        for (Proc proc : of(weapon.tempEnchant)) {
            if (victim.alive() && e.info(proc.spellId()) != null
                    && (always || e.missRoll.getAsDouble() * 100 < proc.chance())) {
                land(e, attacker, map, victim, e.info(proc.spellId()), nowMs, send);
            }
        }
    }

    /** The triggered cast: SPELL_GO, then damage or the debuff, or a resist. */
    private void land(SpellEngine e, Player attacker, GameMap map, Unit victim, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        BiConsumer<Integer, byte[]> toSet = map == null ? send : SpellCleu.sink(map, attacker, victim, send);
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = victim.guid;
        int miss = e.missRoll.getAsDouble() < e.magicMissChance(attacker) ? SpellEngine.SPELL_MISS_MISS
                : e.rules.immunity.whole(e, attacker, victim, sp) ? SpellEngine.SPELL_MISS_IMMUNE : 0;
        toSet.accept(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(attacker.guid, victim.guid, sp.id(), nowMs,
                targets, miss));
        if (miss != 0) {
            toSet.accept(Opcodes.SMSG_SPELLLOGMISS,
                    SpellCastPackets.encodeSpellLogMiss(sp.id(), attacker.guid, victim.guid, miss));
            return;
        }
        effect(e, attacker, victim, sp, nowMs, toSet);
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        if (extras != null) {
            extras.forEach(x -> effect(e, attacker, victim, x, nowMs, toSet));
        }
    }

    private void effect(SpellEngine e, Player attacker, Unit victim, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> toSet) {
        if (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            int[] absorbed = {0};
            int amount = e.rules.amount(attacker, sp) + SpellBonusScaling.damageBonus(attacker, sp);
            int dealt = SchoolAbsorbs.deal(victim, sp.school(), amount, a -> absorbed[0] = a);
            toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                    e.encodeDamageLog(victim.guid, attacker.guid, sp, dealt, absorbed[0], 0));
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim, UpdateFields.UNIT_FIELD_HEALTH));
            toSet.accept(hp.opcode(), hp.payload());
        } else if (sp.effect() == SpellEngine.EFFECT_APPLY_AURA) {
            if (!refreshed(victim, sp, nowMs)) {
                e.applyAuraEffect(attacker, victim, sp, nowMs);
            }
            AuraSlots.sendApply(victim, attacker, sp.id(), sp.durationMs(), sp.durationMs(), toSet);
        } else {
            e.apply(attacker, victim, sp, nowMs);
        }
    }

    /** The same debuff again: a new duration, and one more application when the spell stacks damage ticks. */
    private boolean refreshed(Unit victim, SpellInfo sp, long nowMs) {
        for (int i = 0; i < victim.auras.size(); i++) {
            Unit.Aura a = victim.auras.get(i);
            if (a.spellId() == sp.id()) {
                // Only a tick reads the count back. A stat debuff would need its modifier once per application.
                int limit = sp.aura() == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE
                        ? stackLimit(sp.id()) : 1;
                int stacks = Math.min(limit, a.stacks() + 1);
                victim.auras.set(i, new Unit.Aura(a.spellId(), a.durationMs(), stacks, a.mechanic(),
                        nowMs + sp.durationMs(), a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
                AuraSlots.setApplications(victim, sp.id(), stacks);
                return true;
            }
        }
        return false;
    }

    /** StackAmount: how often a spell can lie on one unit at a time. */
    int stackLimit(int spellId) {
        return stackLimits.getOrDefault(spellId, 1);
    }

    /** Applications of a stacking damage debuff; 1 without the aura. */
    static int stacks(Unit target, int spellId) {
        for (Unit.Aura a : target.auras) {
            if (a.spellId() == spellId) {
                return Math.max(1, a.stacks());
            }
        }
        return 1;
    }
}
