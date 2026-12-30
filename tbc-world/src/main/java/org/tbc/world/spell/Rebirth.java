package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Back from death by a spell: a stone, a trinket or an Ankh of the dead player (Player::GetResurrectionSpellId,
 * Spell::EffectSelfResurrect), or the offer of another player (Spell::EffectResurrect).
 *
 * <p>Changes when: somebody can get up in another way, or with more health.
 * <p>Works with: {@code DeathHandler} (asks which way there is, and uses it), {@code UnitEffects} (the spells of
 * others), {@code SessionTicks} (notes in time what a player carries), {@link SpellMods} (talents).
 */
public final class Rebirth {
    static final int SPELL_FAILED_TARGET_NOT_DEAD = 0x72;
    /** Soulstone Resurrection on the player, and the spell that uses it. */
    private static final Map<Integer, Integer> STONES = Map.of(20707, 3026, 20762, 20758, 20763, 20759, 20764, 20760,
            20765, 20761, 27239, 27240);
    /** Darkmoon Card: Twisting Nether works for one death in ten. */
    private static final int TWISTING_NETHER = 23701;
    private static final int NETHER_REBIRTH = 23700;
    private static final int NETHER_CHANCE = 10;
    private static final int REINCARNATION = 20608;
    private static final int ANKH_REBIRTH = 21169;

    /** What the player gets up with. */
    public record Life(int health, int mana) {
    }

    private Rebirth() {
    }

    /**
     * PLAYER_SELF_RES_SPELL of a living player. The client reads the field when it shows the release window, thus it
     * must be there before the health of zero is.
     */
    public static void foresee(SpellEngine e, Player p, long nowMs) {
        if (!p.alive() || p.ghost) {
            return;
        }
        int spell = spell(e, p, nowMs);
        if (spell != p.getInt(UpdateFields.PLAYER_SELF_RES_SPELL)) {
            p.setInt(UpdateFields.PLAYER_SELF_RES_SPELL, spell);
            var field = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_SELF_RES_SPELL));
            Procs.wire(p).accept(field.opcode(), field.payload());
        }
    }

    /** The best way back at this moment, 0 for none. */
    private static int spell(SpellEngine e, Player p, long nowMs) {
        int stone = p.auras.stream().map(a -> STONES.getOrDefault(a.spellId(), 0)).filter(id -> id != 0).findFirst().orElse(0);
        if (stone != 0) {
            return stone;
        }
        if (!p.hasAura(TWISTING_NETHER) && !p.gear.spells.contains(TWISTING_NETHER)) {
            p.netherRolled = false;
        } else if (!p.netherRolled) {
            p.netherRolled = true;
            p.netherHelps = e.missRoll.getAsDouble() * 100 < NETHER_CHANCE;
        }
        if (p.netherRolled && p.netherHelps) {
            return NETHER_REBIRTH;
        }
        SpellInfo ankh = e.info(ANKH_REBIRTH);
        return ankh != null && p.spells.contains(REINCARNATION) && e.missingReagent(p, ANKH_REBIRTH) == 0
                && p.cooldowns.isSpellReady(ANKH_REBIRTH, e.categories.category(ANKH_REBIRTH), nowMs) ? ANKH_REBIRTH : 0;
    }

    /** The dead player uses {@code spell}: it costs its reagent and starts to wait. Null for an unknown spell. */
    public static Life use(SpellEngine e, Player p, int spell, long nowMs, BiConsumer<Integer, byte[]> send) {
        p.netherRolled = false;
        SpellInfo sp = e.info(spell);
        if (sp == null) {
            return null;
        }
        e.takeReagents(p, spell, send);
        SpellCastFinish.cooldown(e, p, sp, nowMs);
        return life(e, p, sp);
    }

    /** A negative amount is that much health, with the mana in the misc value; a positive one a part of both bars. */
    private static Life life(SpellEngine e, Player p, SpellInfo sp) {
        int amount = SpellMods.value(e, p, sp, 0, (sp.minDmg() + sp.maxDmg()) / 2);
        return amount < 0 ? new Life(-amount, sp.misc())
                : new Life(p.maxHealth() * amount / 100, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) * amount / 100);
    }

    /** Effect 94. */
    public static void self(SpellEngine e, Unit caster, SpellInfo sp) {
        if (!(caster instanceof Player p) || !dead(p)) {
            return;
        }
        Life life = life(e, p, sp);
        if (life.health() > 0) {
            p.setGhost(false);
            getsUp(p, life);
        }
    }

    /** Health and power of a player who is alive again. */
    public static void getsUp(Player p, Life life) {
        int most = p.maxHealth() == 0 ? 100 : p.maxHealth();
        p.setHealth(life.health() <= 0 ? most : Math.min(most, life.health()));
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, Math.min(p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1), life.mana()));
        p.setInt(UpdateFields.UNIT_FIELD_POWER2, 0);
        p.setInt(UpdateFields.UNIT_FIELD_POWER4, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
    }

    /** Effect 18 gives a part of both bars, effect 113 the amounts of the spell. One offer at a time. */
    public static void offer(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int amount) {
        if (caster == null || !(target instanceof Player p) || !dead(p) || p.resurrectGuid != 0) {
            return;
        }
        boolean part = sp.effect() == SpellEngine.EFFECT_RESURRECT;
        p.addResurrectRequest(caster.guid, caster.mapId, caster.x, caster.y, caster.z,
                part ? p.maxHealth() * amount / 100 : amount,
                part ? p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) * amount / 100 : Math.max(0, sp.misc()));
        if (p.session != null) {
            p.session.send(Opcodes.SMSG_RESURRECT_REQUEST,
                    request(caster.guid, caster instanceof Player ? "" : caster.name, false,
                    e.rules.auraTargets.waitsForCorpse(sp.id())));
        }
    }

    /** Only the dead can be raised; the client leaves that to the server. */
    static int castError(Unit target, SpellInfo sp) {
        boolean raises = sp.effect() == SpellEngine.EFFECT_RESURRECT || sp.effect() == SpellEngine.EFFECT_RESURRECT_NEW;
        return !raises || target instanceof Player p && dead(p) ? 0
                : target instanceof Player ? SPELL_FAILED_TARGET_NOT_DEAD : SpellEngine.SPELL_FAILED_BAD_TARGETS;
    }

    /** SMSG_RESURRECT_REQUEST. The client finds the name of a player itself. */
    public static byte[] request(long casterGuid, String name, boolean spiritHealer, boolean waits) {
        byte[] bytes = name == null ? new byte[0] : name.getBytes(StandardCharsets.UTF_8);
        WowBuffer out = new WowBuffer(8 + 4 + bytes.length + 1 + 2);
        out.putU64(casterGuid);
        out.putU32(bytes.length + 1);
        out.putBytes(bytes);
        out.putU8(0);
        out.putU8(spiritHealer ? 1 : 0);
        out.putU8(waits ? 1 : 0);
        return out.array();
    }

    private static boolean dead(Player p) {
        return !p.alive() || p.ghost;
    }
}
