package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.TotemAI;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.effects.UnitEffects;
import org.tbc.world.world.Broadcaster;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The totems of shamans (Spell::DoSummonTotem and Totem.cpp): one for each element, for as long as the spell says. A
 * totem wears its own spells: an aura for the group, or one that casts something every few seconds.
 *
 * <p>Changes when: a totem comes, works or goes in another way. What it does when it strikes is in
 * {@code TotemCombat}.
 * <p>Works with: {@link SpellRules} (holds it and calls it every step), {@link TotemAI} (its behaviour),
 * {@link PartyAreaAuraUpdate} (its aura for the group), {@link SummonProperties} (its element), {@code CreatureCasts}
 * (Grounding Totem, which draws a spell).
 */
public final class Totems {
    private static final Logger log = LoggerFactory.getLogger(Totems.class);
    public static final int SLOTS = 4;
    private static final float DISTANCE = 2f;
    private static final int SPELL_COLUMNS = 10;
    private static final int FAMILY_SHAMAN = 11;
    /** Mana Spring, Healing Stream and Mana Tide reach totems. */
    private static final long REACHES_TOTEMS = 0x4006000L;
    private static final int TOTEMIC_CALL_MANA = 39104;
    private static final int GROUNDING_TOTEM = 5925;
    private static final int TYPE_TOTEM = 11;
    private static final String TOTEM_AI = "TotemAI";
    private static final Set<Integer> HELPS = Set.of(SpellEngine.EFFECT_HEAL, SpellEngine.EFFECT_HEAL_MECHANICAL,
            SpellEngine.EFFECT_HEAL_PCT, SpellEngine.EFFECT_ENERGIZE, SpellEngine.EFFECT_ENERGIZE_PCT);
    /** Where each element stands: SpellTargetDefines.h 41 to 44, turned from where the shaman looks. */
    private static final Map<Integer, Double> ANGLES = Map.of(1, 1.75, 2, 1.25, 3, 0.75, 4, 0.25);

    private record Standing(Creature body, Unit owner, GameMap map, int slot, long untilMs) {
    }

    private record Model(int plain, int races, int own) {
    }

    private final List<Standing> standing = new ArrayList<>();
    private final Map<Integer, int[]> spells = new HashMap<>();
    private final List<Model> models = new ArrayList<>();

    /** What the totem with this creature entry casts. */
    public void put(int entry, int... casts) {
        spells.put(entry, casts);
    }

    /** creature_template_spells of any creature, not only of a totem. */
    int[] spellsOf(int entry) {
        return spells.getOrDefault(entry, new int[0]);
    }

    /** {@code races} has bit n-1 for race n. */
    public void putModel(int plain, int races, int own) {
        models.add(new Model(plain, races, own));
    }

    /** False when {@code sp} summons something else, or nobody can own a totem. */
    boolean summon(SpellEngine e, Unit caster, SpellInfo sp, long nowMs) {
        int element = e.rules.summons.totem(sp.id(), sp.misc());
        GameMap map = e.effectMap;
        Player owner = map == null || element == 0 ? null
                : caster instanceof Player p ? p : PartyMembers.ownerOf((Creature) caster, map);
        boolean npc = caster instanceof Creature c && !c.playerControlledPet && !c.pet;
        CreatureTemplate template = e.objectMgr() == null ? null : e.objectMgr().creature(sp.misc());
        boolean ward = npc && element == 0 && template != null && template.type() == TYPE_TOTEM
                && TOTEM_AI.equals(template.aiName()) && e.rules.summons.ward(sp.id(), sp.misc());
        if (map == null || template == null || !ward && (element == 0 || owner == null && !npc)) {
            return false;
        }
        int slot = element - 1;
        List<Standing> old = ward ? List.of() : of(caster, slot);
        Creature body = body(e, caster, owner, sp, element);
        int duration = Math.max(0, sp.durationMs());
        standing.add(new Standing(body, caster, map, slot, nowMs + duration));
        map.add(body);
        caster.setLastSummon(body);
        if (caster instanceof Player p) {
            p.totems[slot] = body.guid;
            Broadcaster.toPlayer(p, Opcodes.SMSG_TOTEM_CREATED,
                    SpellMiscPackets.encodeTotemCreated(slot, body.guid, duration, sp.id()));
        }
        // Not any sooner: the client answers the loss of a totem that still has its button by clearing that button.
        old.forEach(it -> vanish(e, it));
        for (int spell : spellsOf(sp.misc())) {
            calls(e, map, owner, body, spell, nowMs);
            wear(e, body, spell, nowMs);
        }
        e.wiring().visibilityUpdater().accept(body);
        Broadcaster.nearby(map, body, GameMap.VISIBILITY, Opcodes.SMSG_GAMEOBJECT_SPAWN_ANIM_OBSOLETE, guid(body));
        return true;
    }

    private Creature body(SpellEngine e, Unit caster, Player owner, SpellInfo sp, int element) {
        float angle = caster.o + (float) (Math.PI * ANGLES.getOrDefault(element, 0.0));
        SpellDestinations.Place spot = e.rules.scripts.leapEnd(caster, angle, DISTANCE);
        Creature body = e.objectMgr().spawnCreature(sp.misc(), caster.mapId, spot == null ? caster.x : spot.x(),
                spot == null ? caster.y : spot.y(), spot == null ? caster.z : spot.z(), caster.o, null);
        body.totem = true;
        body.temporarySummon = true;
        body.totemOf = caster;
        body.representedCharacter = ThreatModifiers.characterOf(caster);
        body.ai = new TotemAI();
        body.eventAi = null;
        body.level = caster.level;
        body.setInt(UpdateFields.UNIT_FIELD_LEVEL, caster.level);
        body.setFaction(caster.faction);
        int health = (sp.minDmg() + sp.maxDmg()) / 2;
        if (health > 0) {
            body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, health);
            body.setHealth(health);
        }
        // The totem of a companion belongs to the player for the group, for threat and for the kill.
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner == null ? caster.guid : owner.guid);
        body.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, caster.guid);
        body.setInt(UpdateFields.UNIT_CREATED_BY_SPELL, sp.id());
        if (owner != null) {
            body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        }
        int race = caster.getInt(UpdateFields.UNIT_FIELD_BYTES_0) & 0xFF;
        int model = body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID);
        models.stream().filter(m -> m.plain == model && race > 0 && (m.races & 1 << race - 1) != 0).findFirst()
                .ifPresent(m -> body.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, m.own));
        return body;
    }

    /** Fire and Earth Elemental Totem: one of the effects of the spell of the totem summons the elemental. */
    private static void calls(SpellEngine e, GameMap map, Player owner, Creature body, int spell, long nowMs) {
        SpellInfo sp = e.info(spell);
        if (sp != null && owner != null) {
            Stream.concat(Stream.of(sp), Objects.requireNonNullElse(e.extraEffectsOf(spell), List.<SpellInfo>of()).stream())
                    .filter(effect -> effect.effect() == SpellEngine.EFFECT_SUMMON)
                    .forEach(effect -> PlayerSummons.fromTotem(e, map, owner, body, effect, nowMs));
        }
    }

    /** What has a cast time goes to an enemy; the rest is an aura that stays as long as the totem does. */
    private static void wear(SpellEngine e, Creature body, int spell, long nowMs) {
        SpellInfo sp = e.info(spell);
        if (sp == null) {
            return;
        }
        if (sp.castTimeMs() > 0) {
            body.totemSpell = spell;
            return;
        }
        if (sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY
                && sp.aura() != AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL) {
            // Earthgrab and Cyclone hold whoever is near once, and some totems call a helper.
            if (!body.playerControlled() && (e.rules.area.covers(spell) || sp.effect() == SpellEngine.EFFECT_SUMMON)) {
                body.afterSpawn = List.of(casts -> casts.cast(body, body, spell));
            }
            return;
        }
        e.apply(body, body, sp, nowMs);
        PartyAreaAuraUpdate.others(e, body, body, sp, nowMs);
        body.auras.replaceAll(a -> a.spellId() != spell ? a
                : new Unit.Aura(spell, 0, a.stacks(), a.mechanic(), 0, a.amplitudeMs(), a.nextTickAtMs(), body.guid));
    }

    /** The spells with which its auras answer a blow, after their chance. */
    public List<Integer> answers(SpellEngine e, Creature totem) {
        return totem.auras.stream().map(a -> e.rules.procRules.of(a.spellId()))
                .filter(rule -> rule != null && (rule.flags() & ProcRules.TAKE_ANY_DAMAGE) != 0
                        && e.missRoll.getAsDouble() * 100 < rule.chance())
                .flatMap(rule -> rule.effects().stream()).filter(ProcRules.Effect::casts).map(ProcRules.Effect::spell)
                .toList();
    }

    /** Totem::Update. */
    void update(SpellEngine e, long nowMs) {
        for (Standing it : List.copyOf(standing)) {
            boolean here = it.owner instanceof Player p ? it.map.players.get(p.guid) == p
                    : it.map.creatures.get(it.owner.guid) == it.owner;
            if (nowMs >= it.untilMs || !here || !it.owner.alive() || !it.body.alive()
                    || it.map.creatures.get(it.body.guid) != it.body) {
                vanish(e, it);
            }
        }
    }

    /** 1 to 4 when {@code sp} puts down a totem, else 0. */
    public static int element(SpellEngine e, SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_SUMMON ? e.rules.summons.totem(sp.id(), sp.misc()) : 0;
    }

    /** Whether {@code owner} has a totem of the element of {@code sp} within {@code yards}. */
    public boolean stands(SpellEngine e, Unit owner, SpellInfo sp, float yards) {
        int slot = element(e, sp) - 1;
        return standing.stream().anyMatch(it -> it.owner == owner && it.slot == slot && owner.distance2d(it.body) <= yards);
    }

    /** Whose totem {@code body} is, or null. A companion has talents of its own. */
    Player shaman(Unit body) {
        return standing.stream().filter(it -> it.body == body).findFirst()
                .map(it -> ThreatModifiers.characterOf(it.owner)).orElse(null);
    }

    /** The totems on {@code map}. */
    public List<Creature> on(GameMap map) {
        return standing.stream().filter(it -> it.map == map).map(Standing::body).toList();
    }

    private List<Standing> of(Unit owner, int slot) {
        return standing.stream().filter(it -> it.owner == owner && it.slot == slot).toList();
    }

    /** The player clicked it away. */
    public boolean dismiss(SpellEngine e, Unit owner, int slot) {
        List<Standing> gone = of(owner, slot);
        gone.forEach(it -> vanish(e, it));
        return !gone.isEmpty();
    }

    /** Effect 110, Totemic Call: every totem goes, and a part of its mana comes back. */
    public void recall(SpellEngine e, Unit owner, SpellInfo sp) {
        int percent = (sp.minDmg() + sp.maxDmg()) / 2;
        int mana = 0;
        for (Standing it : standing.stream().filter(it -> it.owner == owner).toList()) {
            SpellInfo by = e.info(it.body.getInt(UpdateFields.UNIT_CREATED_BY_SPELL));
            if (by != null && owner.holder() != null) {
                mana += SpellPowerCost.powerCost(owner.holder(), by) * percent / 100;
            }
            vanish(e, it);
        }
        if (owner instanceof Player p) {
            p.destroyAllTotems();
        }
        if (mana > 0) {
            energize(e, owner, owner, TOTEMIC_CALL_MANA, mana);
        }
    }

    private void vanish(SpellEngine e, Standing it) {
        standing.remove(it);
        Creature body = it.body;
        // Whoever was drawn to a Grounding Totem or fights this one must not find it any more.
        body.setHealth(0);
        if (it.owner instanceof Player p && p.totems[it.slot] == body.guid) {
            p.totems[it.slot] = 0;
        }
        it.map.remove(body);
        if (it.owner instanceof Creature shaman) {
            PartyAreaAuraUpdate.update(e, shaman, it.map);
        }
        for (Player near : it.map.players.values()) {
            if (near.session != null && near.session.hasSeen(body.guid)) {
                near.session.send(Opcodes.SMSG_GAMEOBJECT_DESPAWN_ANIM, guid(body));
                near.session.destroyObject(body.guid, guid(body));
            }
        }
    }

    private static byte[] guid(Creature body) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(body.guid);
        return b.array();
    }

    /** Spell::EffectDummy of Mana Tide: six percent of the mana of everyone who uses mana. */
    public static void manaTide(SpellEngine e, Creature totem, Unit target, int spell, int percent) {
        if (target.alive() && target.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24 == Player.POWER_MANA) {
            energize(e, totem, target, spell, target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) * percent / 100);
        }
    }

    private static void energize(SpellEngine e, Unit from, Unit to, int spell, int mana) {
        int before = to.getInt(UpdateFields.UNIT_FIELD_POWER1);
        UnitEffects.energize(to, mana, Player.POWER_MANA);
        int gained = to.getInt(UpdateFields.UNIT_FIELD_POWER1) - before;
        if (gained > 0 && e.effectMap != null) {
            var send = Broadcaster.messageToSetSink(e.effectMap, from, to, GameMap.VISIBILITY);
            send.accept(Opcodes.SMSG_SPELLENERGIZELOG,
                    SpellCastPackets.encodeEnergizeLog(to.guid, from.guid, spell, Player.POWER_MANA, gained));
            var bar = UpdateBuilder.maybeCompress(UpdateBuilder.values(to, UpdateFields.UNIT_FIELD_POWER1));
            send.accept(bar.opcode(), bar.payload());
        }
    }

    /** Totem::IsImmuneToSpellEffect: nobody curses, heals or feeds a totem. */
    static boolean refuses(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (!(target instanceof Creature c) || c.totemOf == null || caster == target) {
            return false;
        }
        SpellRules.Row row = e.rules.of(sp.id());
        if (row.family() == FAMILY_SHAMAN && (row.familyFlags() & REACHES_TOTEMS) != 0) {
            return false;
        }
        return HELPS.contains(sp.effect())
                || sp.effect() == SpellEngine.EFFECT_APPLY_AURA && e.rules.auraTargets.harmful(sp.id());
    }

    /** Unit::SelectMagnetTarget: a Grounding Totem takes the harmful spell that was meant for {@code target}. */
    public static Unit magnet(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (sp == null || caster == target || sp.school() <= 1 || !target.hasSpellMagnet()
                || !e.rules.auraTargets.harmful(sp.id())) {
            return target;
        }
        Unit magnet = target.takeSpellMagnet();
        return magnet == null ? target : magnet;
    }

    /** TotemAI::SpellHit: a Grounding Totem ends with the spell it took. */
    public static void spent(Unit magnet) {
        if (magnet instanceof Creature c && c.entry == GROUNDING_TOTEM) {
            c.setHealth(0);
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM creature_template_spells WHERE setId = 0")) {
            while (rs.next()) {
                List<Integer> casts = new ArrayList<>();
                for (int i = 1; i <= SPELL_COLUMNS; i++) {
                    if (rs.getInt("spell" + i) != 0) {
                        casts.add(rs.getInt("spell" + i));
                    }
                }
                put(rs.getInt("entry"), casts.stream().mapToInt(Integer::intValue).toArray());
            }
        } catch (Exception e) {
            log.warn("creature_template_spells not loaded, totems do nothing: {}", e.getMessage());
        }
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT modelid, racemask, modelid_racial FROM creature_model_race "
                     + "WHERE modelid_racial <> 0")) {
            while (rs.next()) {
                putModel(rs.getInt(1), rs.getInt(2), rs.getInt(3));
            }
        } catch (Exception e) {
            log.warn("creature_model_race not loaded: {}", e.getMessage());
        }
    }
}
