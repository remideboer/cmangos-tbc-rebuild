package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.ItemEffects;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * Enchants on items: poisons, oils and stones that wear off, and the lasting ones of enchanters.
 * SpellItemEnchantment.dbc says what an enchant adds, which spell it casts and how often. Control flow from CMaNGOS
 * Spell::EffectEnchantItemPerm, EffectEnchantItemTmp, Player::ApplyEnchantment, CastItemCombatSpell and
 * UpdateEnchantTime.
 *
 * <p>Changes when: an enchant can do something new, or wears off in another way.
 * <p>Works with: {@link ChanceOnHit} (lines of the weapon itself), {@link ShamanWeapons} (enchants of a shaman),
 * {@link MeleeAbility} (a poison that is a blow), {@code AuraPulseService} (lets them wear off), {@link DbcFile}
 * (reads the enchants).
 */
public final class WeaponEnchants {
    private static final Logger log = LoggerFactory.getLogger(WeaponEnchants.class);
    private static final int PERM_ENCHANTMENT_SLOT = 0;
    private static final int TEMP_ENCHANTMENT_SLOT = 1;
    private static final int TYPE_COMBAT_SPELL = 1;
    private static final int TYPE_DAMAGE = 2;
    private static final int TYPE_EQUIP_SPELL = 3;
    private static final int TYPE_RESISTANCE = 4;
    private static final int TYPE_STAT = 5;
    /** Rockbiter Weapon: damage for each second between two blows, for a shaman alone. */
    private static final int TYPE_TOTEM = 6;
    private static final int TRIGGER_ON_EQUIP = 1;
    private static final int COLUMN_VISUAL = 30;
    static final int SPELL_FAILED_EQUIPPED_ITEM_CLASS = 0x1B;
    static final int SPELL_FAILED_ITEM_NOT_FOUND = 0x29;
    static final int SPELL_FAILED_LOWLEVEL = 0x2D;
    private static final int DEFAULT_SECONDS = 3600;
    /** An enchant of a totem without a duration of its own. */
    private static final int HELD_SECONDS = 10;
    private static final int VISIBLE_ITEM_SIZE = 16;
    /** Columns of one enchant effect: type at 1..3, amount at 4..6, spell at 10..12. */
    private static final int EFFECTS = 3;
    /** Id, duration and charges per enchantment slot of an item. */
    private static final int SLOT_FIELDS = 3;
    static final float WEAPON_PROC_PER_SECOND = 1.8f;

    /** {@code chance} in percent per landed hit; 0 leaves it to the speed of the weapon. */
    public record Proc(int spellId, int chance) {
    }

    /** What an item must be to take the enchant of a spell. Masks of 0 allow everything. */
    public record Fits(int itemClass, int subClasses, int inventoryTypes, int itemLevel) {
        private boolean covers(ItemTemplate t) {
            return (itemClass < 0 || t.itemClass == itemClass)
                    && (subClasses == 0 || (subClasses & 1 << t.subClass) != 0)
                    && (inventoryTypes == 0 || (inventoryTypes & 1 << t.inventoryType) != 0);
        }
    }

    private final Map<Integer, List<Proc>> procs = new HashMap<>();
    private final Map<Integer, Integer> stackLimits = new HashMap<>();
    private final Map<Integer, ItemTemplate> gear = new HashMap<>();
    private final Map<Integer, IntFunction<ItemTemplate>> scalable = new HashMap<>();
    private final Map<Integer, Integer> perSecond = new HashMap<>();
    private final Map<Integer, Integer> visuals = new HashMap<>();
    private final Map<Integer, Fits> fits = new HashMap<>();
    /** spell_proc_item_enchant: procs per minute of an enchant spell. */
    private final Map<Integer, Float> perMinute = new HashMap<>();

    public void put(int enchantId, Proc... casts) {
        procs.put(enchantId, List.of(casts));
    }

    public void putFits(int spellId, Fits item) {
        fits.put(spellId, item);
    }

    public void putPerMinute(int spellId, float rate) {
        perMinute.put(spellId, rate);
    }

    /** What an enchant adds, in the shape of an item; its flat weapon damage is {@code dmgMin[0]}. Null: nothing. */
    public ItemTemplate gear(int enchantId) {
        return gear.get(enchantId);
    }

    /** The enchant of a suffix has no amount of its own; the item says how much it gives. */
    public ItemTemplate gear(int enchantId, int amount) {
        IntFunction<ItemTemplate> scaled = amount == 0 ? null : scalable.get(enchantId);
        return scaled == null ? gear(enchantId) : scaled.apply(amount);
    }

    public void putScalable(int enchantId, IntFunction<ItemTemplate> gives) {
        scalable.put(enchantId, gives);
    }

    public void putGear(int enchantId, ItemTemplate adds) {
        gear.put(enchantId, adds);
    }

    public void putPerSecond(int enchantId, int damage) {
        perSecond.put(enchantId, damage);
    }

    /** What the enchant adds to every blow of this weapon. */
    public int blow(Player p, Item weapon, int enchantId) {
        ItemTemplate flat = gear.get(enchantId);
        int slow = p.clazz == Player.CLASS_SHAMAN ? perSecond.getOrDefault(enchantId, 0) * weapon.delay / 1000 : 0;
        return slow + (flat == null ? 0 : (int) flat.dmgMin[0]);
    }

    /** The spells that the enchant keeps on whoever wears the item. */
    int[] equipSpells(int enchantId) {
        ItemTemplate worn = gear.get(enchantId);
        return worn == null ? new int[0] : worn.spellId;
    }

    /** ItemVisuals.dbc id: the glow on the character screen. */
    public int visual(int enchantId) {
        return visuals.getOrDefault(enchantId, 0);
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
            ItemTemplate adds = new ItemTemplate();
            boolean counts = false;
            for (int i = 0; i < EFFECTS; i++) {
                int amount = row[4 + i];
                int spell = row[10 + i];
                if (row[1 + i] == TYPE_COMBAT_SPELL && spell != 0) {
                    casts.add(new Proc(spell, amount));
                } else if (row[1 + i] == TYPE_TOTEM) {
                    putPerSecond(row[0], amount);
                } else {
                    counts |= read(adds, i, row[1 + i], amount, spell);
                }
            }
            if (!casts.isEmpty()) {
                procs.put(row[0], casts);
            }
            if (counts) {
                gear.put(row[0], adds);
                putScalable(row[0], amount -> scaled(row, amount));
            }
            if (row.length > COLUMN_VISUAL) {
                visuals.put(row[0], row[COLUMN_VISUAL]);
            }
        }
    }

    private static ItemTemplate scaled(int[] row, int amount) {
        ItemTemplate adds = new ItemTemplate();
        for (int i = 0; i < EFFECTS; i++) {
            read(adds, i, row[1 + i], row[4 + i] == 0 ? amount : row[4 + i], row[10 + i]);
        }
        return adds;
    }

    /** The third column is a spell, a school or an ItemModType, depending on the type. */
    private static boolean read(ItemTemplate adds, int effect, int type, int amount, int what) {
        switch (type) {
            case TYPE_DAMAGE -> adds.dmgMin[0] += amount;
            case TYPE_EQUIP_SPELL -> {
                adds.spellId[effect] = what;
                adds.spellTrigger[effect] = TRIGGER_ON_EQUIP;
            }
            case TYPE_RESISTANCE -> resistance(adds, what, amount);
            case TYPE_STAT -> {
                adds.statType[effect] = what;
                adds.statValue[effect] = amount;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void resistance(ItemTemplate adds, int school, int amount) {
        switch (school) {
            case 0 -> adds.armor += amount;
            case 1 -> adds.holyRes += amount;
            case 2 -> adds.fireRes += amount;
            case 3 -> adds.natureRes += amount;
            case 4 -> adds.frostRes += amount;
            case 5 -> adds.shadowRes += amount;
            case 6 -> adds.arcaneRes += amount;
            default -> { }
        }
    }

    /** What the spells of enchanters ask of the item, and the procs per minute. */
    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, EquippedItemClass, EquippedItemSubClassMask, "
                     + "EquippedItemInventoryTypeMask, BaseLevel FROM spell_template WHERE Effect1 IN (53, 54)")) {
            while (rs.next()) {
                putFits(rs.getInt("Id"), new Fits(rs.getInt("EquippedItemClass"),
                        SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"),
                        SpellTemplateLoader.sqlInt(rs, "EquippedItemInventoryTypeMask"), rs.getInt("BaseLevel")));
            }
        } catch (Exception e) {
            log.warn("enchant requirements not loaded, every item takes every enchant: {}", e.getMessage());
        }
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT entry, ppmRate FROM spell_proc_item_enchant")) {
            while (rs.next()) {
                putPerMinute(rs.getInt("entry"), rs.getFloat("ppmRate"));
            }
        } catch (Exception e) {
            log.warn("spell_proc_item_enchant not loaded: {}", e.getMessage());
        }
    }

    /** Spell::CheckCast and CheckItems for an enchant: 0 when the item takes it. */
    int castError(SpellEngine e, Player caster, SpellInfo sp, SpellCastTargets targets) {
        if (sp.effect() != SpellEngine.EFFECT_ENCHANT_ITEM && sp.effect() != SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY) {
            return 0;
        }
        Fits needed = fits.get(sp.id());
        if (needed == null) {
            return 0;
        }
        Item item = carried(caster, targets.itemGuid);
        ItemTemplate t = item == null || e.objectMgr() == null ? null : e.objectMgr().item(item.entry);
        if (t == null) {
            return SPELL_FAILED_ITEM_NOT_FOUND;
        }
        if (!needed.covers(t)) {
            return SPELL_FAILED_EQUIPPED_ITEM_CLASS;
        }
        return sp.effect() == SpellEngine.EFFECT_ENCHANT_ITEM && t.itemLevel < needed.itemLevel()
                ? SPELL_FAILED_LOWLEVEL : 0;
    }

    /** The item a player aimed this enchant, this attempt at its lock or his pet at; null for every other spell. */
    static Item target(Player caster, SpellInfo sp, SpellCastTargets targets) {
        if (sp.effect() == SpellEngine.EFFECT_ENCHANT_ITEM || sp.effect() == SpellEngine.EFFECT_FEED_PET || Locks.opens(sp)) {
            return carried(caster, targets.itemGuid);
        }
        Item item = sp.effect() == SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY ? carried(caster, targets.itemGuid) : null;
        return item != null && item.itemClass == Player.ITEM_CLASS_WEAPON ? item : null;
    }

    /** Whether {@code sp} is the enchant of a shaman or a poison: for a while, on a weapon of the caster. */
    public static boolean imbues(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY || ShamanWeapons.rockbiter(sp.id());
    }

    /** The weapon of a companion that gets {@code sp}: one without such an enchant, else the one that loses it first. */
    public Item toImbue(SpellEngine e, Player character, SpellInfo sp) {
        Fits needed = fits.get(sp.id());
        return Stream.of(Player.EQUIPMENT_SLOT_MAINHAND, Player.EQUIPMENT_SLOT_OFFHAND).map(character.durability::usable)
                .filter(item -> item != null && item.itemClass == Player.ITEM_CLASS_WEAPON)
                .filter(item -> needed == null || e.objectMgr().item(item.entry) == null
                        || needed.covers(e.objectMgr().item(item.entry)))
                .min(Comparator.comparingLong(item -> item.tempEnchant == 0 ? 0 : item.tempEnchantUntilMs)).orElse(null);
    }

    /** A companion casts {@code sp} on its weapon. False when it is no such spell. */
    public boolean imbue(SpellEngine e, Player character, SpellInfo sp, long nowMs) {
        if (!imbues(sp)) {
            return false;
        }
        Item weapon = toImbue(e, character, sp);
        if (ShamanWeapons.rockbiter(sp.id())) {
            ShamanWeapons.rockbiter(e, character, sp.id(), nowMs, null);
        } else if (weapon != null) {
            ItemEffects.enchantItemTemporary(character, weapon, sp.misc());
            started(character, weapon, sp, nowMs, null);
        }
        return true;
    }

    static Item carried(Player owner, long itemGuid) {
        if (itemGuid == 0) {
            return null;
        }
        for (Item item : owner.items.values()) {
            if (UpdateBuilder.itemGuid(item) == itemGuid) {
                return item;
            }
        }
        return null;
    }

    /** A lasting enchant is on the item: show it, and let it count when the item is worn. */
    public static void lasting(Unit caster, Item item, BiConsumer<Integer, byte[]> send) {
        if (caster instanceof Player owner && item != null) {
            publish(owner, item, PERM_ENCHANTMENT_SLOT, item.enchant, send);
            owner.dirty = true;
        }
    }

    /** The enchant of {@code sp} is on the item: start its clock and show it. Base points are the seconds. */
    public static void started(Unit caster, Item item, SpellInfo sp, long nowMs, BiConsumer<Integer, byte[]> send) {
        if (!(caster instanceof Player owner) || item == null || item.tempEnchant != sp.misc()) {
            return;
        }
        // CMaNGOS reads 0 as "no duration given"; the 8606 rows carry base points 0 plus one die.
        run(owner, item, sp.maxDmg() > 1 ? sp.maxDmg() : DEFAULT_SECONDS, nowMs, send);
    }

    /** A Flametongue or Windfury Totem put its enchant on the weapon in the main hand of {@code target}. */
    public static void held(SpellEngine e, Unit totem, Unit target, SpellInfo sp, long nowMs) {
        Player owner = target.holder();
        Item item = owner == null ? null : owner.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND);
        if (item != null && item.tempEnchant == sp.misc()) {
            item.totemBonus = ShamanWeapons.totemBonus(e, e.rules.totems.shaman(totem), sp.misc());
            run(owner, item, sp.durationMs() > 0 ? sp.durationMs() / 1000 : HELD_SECONDS, nowMs,
                    owner.session == null ? null : owner.session::send);
        }
    }

    private static void run(Player owner, Item item, int seconds, long nowMs, BiConsumer<Integer, byte[]> send) {
        item.tempEnchantMs = seconds * 1000;
        item.tempEnchantUntilMs = nowMs + item.tempEnchantMs;
        publish(owner, item, TEMP_ENCHANTMENT_SLOT, item.tempEnchant, send);
        if (send != null) {
            sendDuration(owner, item, seconds, send);
        }
    }

    /** SendEnchantmentDurations at login. */
    public static void sendDurations(Player owner, long nowMs, BiConsumer<Integer, byte[]> send) {
        for (Item item : owner.items.values()) {
            if (item.tempEnchantUntilMs > nowMs) {
                sendDuration(owner, item, (int) ((item.tempEnchantUntilMs - nowMs) / 1000), send);
            }
        }
    }

    private static void sendDuration(Player owner, Item item, int seconds, BiConsumer<Integer, byte[]> send) {
        WowBuffer b = new WowBuffer(24);
        b.putU64(UpdateBuilder.itemGuid(item));
        b.putU32(TEMP_ENCHANTMENT_SLOT);
        b.putU32(seconds);
        b.putU64(owner.guid);
        send.accept(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE, b.array());
    }

    public static void clear(Player owner, Item item, BiConsumer<Integer, byte[]> send) {
        item.tempEnchant = 0;
        item.tempEnchantMs = 0;
        item.tempEnchantUntilMs = 0;
        publish(owner, item, TEMP_ENCHANTMENT_SLOT, item.tempEnchant, send);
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
    private static void publish(Player owner, Item item, int slot, int enchant, BiConsumer<Integer, byte[]> send) {
        boolean worn = item.bag == 0 && item.slot < Player.EQUIPMENT_SLOT_END;
        int visible = UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + item.slot * VISIBLE_ITEM_SIZE + 1 + slot;
        if (worn) {
            owner.setInt(visible, enchant);
            owner.gearStale = true;
        }
        if (send == null) {
            return;
        }
        int field = UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + slot * SLOT_FIELDS;
        var fields = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(item, field, field + 1));
        send.accept(fields.opcode(), fields.payload());
        if (worn) {
            var glow = UpdateBuilder.maybeCompress(UpdateBuilder.values(owner, visible));
            send.accept(glow.opcode(), glow.payload());
        }
    }

    /** A weapon hit landed: every enchant spell of that hand rolls its own chance. */
    public void hit(SpellEngine e, Unit attacker, GameMap map, Unit victim, boolean offhand, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        cast(e, attacker, map, victim, offhand, false, nowMs, send);
    }

    /** Shiv: the offhand enchant always goes off. */
    void shiv(SpellEngine e, Unit attacker, GameMap map, Unit victim, long nowMs, BiConsumer<Integer, byte[]> send) {
        cast(e, attacker, map, victim, true, true, nowMs, send);
    }

    private void cast(SpellEngine e, Unit attacker, GameMap map, Unit victim, boolean offhand, boolean always,
            long nowMs, BiConsumer<Integer, byte[]> send) {
        Player character = Procs.character(attacker);
        Item weapon = character == null ? null
                : character.durability.usable(offhand ? Player.EQUIPMENT_SLOT_OFFHAND : Player.EQUIPMENT_SLOT_MAINHAND);
        if (weapon == null || character.attackTimes.claws()) {
            return;
        }
        if (!always) {
            e.rules.chanceOnHit.hit(e, attacker, map, victim, weapon, nowMs, send);
            ShamanWeapons.hit(e, attacker, map, victim, weapon, offhand, nowMs, send);
        }
        // Shiv lets the poison go off, not the enchant of the enchanter.
        for (int enchant : always ? new int[] {weapon.tempEnchant} : new int[] {weapon.enchant, weapon.tempEnchant}) {
            for (Proc proc : of(enchant)) {
                if (victim.alive() && e.catalog.info(proc.spellId()) != null
                        && !(attacker.extraAttacks() > 0 && ChanceOnHit.givesAttacks(e, e.catalog.info(proc.spellId())))
                        && (always || e.missRoll.getAsDouble() * 100 < chance(e, proc, weapon))) {
                    Unit gets = helps(e, proc.spellId()) ? attacker : victim;
                    spread(e, attacker, map, gets, ShamanWeapons.blow(e, attacker, weapon, e.catalog.info(proc.spellId())), nowMs, send);
                }
            }
        }
    }

    /** Procs per minute, else the fixed chance, else what the speed of the weapon gives. */
    private float chance(SpellEngine e, Proc proc, Item weapon) {
        // The table has the first rank only.
        Float rate = perMinute.get(e.rules.stacking.firstRank(proc.spellId()));
        if (rate != null) {
            return weapon.delay * rate / 600f;
        }
        return proc.chance() != 0 ? proc.chance() : weapon.delay * WEAPON_PROC_PER_SECOND / 1000f;
    }

    /** IsPositiveSpell: Crusader strengthens the one who strikes. Known spells only; the rest is meant for the victim. */
    static boolean helps(SpellEngine e, int spellId) {
        return e.rules.auraTargets.known(spellId) && !e.rules.auraTargets.harmful(spellId)
                && e.rules.auraTargets.positive(spellId);
    }

    /** As {@link #land}, but a spell with an area reaches everyone in it, such as the party of Unleashed Rage. */
    void spread(SpellEngine e, Unit attacker, GameMap map, Unit chosen, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        if (map == null || !e.rules.area.covers(sp.id())) {
            land(e, attacker, map, chosen, sp, nowMs, send);
            return;
        }
        // Whoever cast the blow follows up on the one it was aimed at.
        SpellCastTargets at = new SpellCastTargets();
        at.mask = SpellCastTargets.UNIT;
        at.unitGuid = chosen.guid;
        if (attacker instanceof Player p) {
            TriggeredSpells.around(e, p, map, chosen, sp, at, nowMs);
            return;
        }
        for (AreaTargets.Hit hit : e.rules.area.of(e, map, attacker, chosen, sp, at)) {
            int before = hit.unit().health();
            if (!hit.silent()) {
                land(e, attacker, map, hit.unit(), sp, nowMs, send);
            }
            if (hit.unit() != chosen && hit.unit() instanceof org.tbc.world.entity.Creature c && c.health() < before) {
                e.rules.scripts.struck(attacker, c, before, sp.id());
            }
        }
    }

    /** The triggered cast: SPELL_GO, then damage or the debuff, or a resist. An effect can be meant for the attacker. */
    void land(SpellEngine e, Unit attacker, GameMap map, Unit chosen, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        Unit victim = e.rules.auraTargets.unitFor(sp.id(), 0, attacker, chosen, null);
        BiConsumer<Integer, byte[]> toSet = map == null ? send : SpellCleu.sink(map, attacker, victim, send);
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = victim.guid;
        // The Rend of a Bloodrazor can miss too.
        MeleeAbility.Hit stopped = victim == attacker ? null : MeleeAbility.stopped(e, attacker, victim, sp);
        int miss = stopped == null ? 0 : stopped.missInfo();
        toSet.accept(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(attacker.guid, victim.guid, sp.id(), nowMs,
                targets, miss));
        if (miss != 0) {
            return;
        }
        reached(e, attacker, victim, chosen, sp, nowMs, toSet);
    }

    /** As {@link #land}, for a spell that cannot miss, such as the Sunder Armor of a Devastate that hit. */
    void certain(SpellEngine e, Unit attacker, GameMap map, Unit victim, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        BiConsumer<Integer, byte[]> toSet = map == null ? send : SpellCleu.sink(map, attacker, victim, send);
        toSet.accept(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(attacker.guid, victim.guid, sp.id(), nowMs,
                SpellCastTargets.unit(victim.guid), 0));
        reached(e, attacker, victim, victim, sp, nowMs, toSet);
    }

    private void reached(SpellEngine e, Unit attacker, Unit victim, Unit chosen, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> toSet) {
        if (MeleeAbility.covers(e, sp)) {
            // Seal of Command strikes with the weapon.
            MeleeAbility.publish(attacker.guid, victim, sp, MeleeAbility.strike(e, attacker, victim, sp, nowMs), toSet);
            return;
        }
        var healed = victim.heals.mark();
        PowerBars bars = PowerBars.of(victim);
        effect(e, attacker, victim, sp, nowMs, toSet);
        gained(e, attacker, victim, sp, healed, bars, toSet);
        List<SpellInfo> extras = e.catalog.extraEffectsOf(sp.id());
        for (int i = 0; extras != null && i < extras.size(); i++) {
            effect(e, attacker, e.rules.auraTargets.unitFor(sp.id(), i + 1, attacker, chosen, null), extras.get(i), nowMs,
                    toSet);
        }
    }

    /** The health and power that the first effect gave, in the log and on the bars. */
    private static void gained(SpellEngine e, Unit attacker, Unit unit, SpellInfo sp,
            org.tbc.world.entity.HealsTaken.Mark before, PowerBars bars, BiConsumer<Integer, byte[]> toSet) {
        int healed = unit.heals.since(before);
        if (healed > 0) {
            toSet.accept(Opcodes.SMSG_SPELLHEALLOG,
                    SpellCastPackets.encodeHealLog(unit.guid, attacker.guid, sp.id(), healed, unit.heals.critSince(before)));
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, UpdateFields.UNIT_FIELD_HEALTH));
            toSet.accept(hp.opcode(), hp.payload());
        }
        if (sp.effect() == SpellEngine.EFFECT_ENERGIZE && bars.gained(sp.misc()) > 0) {
            toSet.accept(Opcodes.SMSG_SPELLENERGIZELOG,
                    SpellCastPackets.encodeEnergizeLog(unit.guid, attacker.guid, sp.id(), sp.misc(), bars.gained(sp.misc())));
        }
        bars.send(toSet);
    }

    private void effect(SpellEngine e, Unit attacker, Unit victim, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> toSet) {
        if (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            int[] absorbed = {0};
            int amount = e.rules.growth.grown(attacker, sp.id(), 0, SpellMods.rolled(e, sp)) + SpellBonusScaling.damageBonus(e, attacker, victim, sp);
            boolean outer = e.rules.traits.takeCrit();
            amount = e.rules.traits.damage(e, attacker, victim, sp, amount);
            boolean crit = e.rules.traits.takeCrit();
            e.rules.traits.keepCrit(outer);
            int dealt = DamageRage.taken(attacker, victim, SchoolAbsorbs.deal(attacker, victim, sp.school(), amount,
                    e.rules.resists.part(e, attacker, victim, sp, false), a -> absorbed[0] = a));
            toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                    SpellCastPackets.encodeDamageLog(victim.guid, attacker.guid, sp, dealt, absorbed[0],
                            e.rules.resists.last(), 0, crit));
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim, UpdateFields.UNIT_FIELD_HEALTH));
            toSet.accept(hp.opcode(), hp.payload());
        } else if (sp.effect() == SpellEngine.EFFECT_APPLY_AURA) {
            // The first aura of a spell has the clock; the others only add what they do.
            boolean leads = AuraModifiers.leads(e, sp);
            boolean ticks = sp.aura() == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE;
            boolean anew = !ticks && stackLimit(sp.id()) > 1;
            int carried = leads && ticks ? RollingDamage.left(victim, sp.id(), nowMs) : 0;
            if (!leads || anew || !refreshed(victim, sp, nowMs)) {
                e.apply(attacker, victim, sp, nowMs);
            }
            if (leads && ticks && !sp.equals(e.catalog.info(sp.id()))) {
                RollingDamage.put(victim, sp, carried, nowMs);
            }
            victim.auras.stream().filter(a -> leads && a.spellId() == sp.id()).findFirst().ifPresent(a ->
                    AuraSlots.sendApply(victim, attacker, sp.id(), a.durationMs(), a.durationMs(), toSet));
        } else {
            e.apply(attacker, victim, sp, nowMs);
        }
    }

    /** The same debuff again: a new duration, and one more application when the spell stacks damage ticks. */
    private boolean refreshed(Unit victim, SpellInfo sp, long nowMs) {
        for (int i = 0; i < victim.auras.size(); i++) {
            Unit.Aura a = victim.auras.get(i);
            if (a.spellId() == sp.id()) {
                int limit = stackLimit(sp.id());
                int stacks = Math.min(limit, a.stacks() + 1);
                victim.auras.set(i, new Unit.Aura(a.spellId(), a.durationMs(), stacks, a.mechanic(),
                        a.durationMs() > 0 ? nowMs + a.durationMs() : 0, a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
                AuraSlots.setApplications(victim, sp.id(), stacks);
                return true;
            }
        }
        return false;
    }

    /** StackAmount: how often a spell can lie on one unit at a time. */
    public int stackLimit(int spellId) {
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
