package org.tbc.world.content;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAiStore;
import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Unit;
import org.tbc.world.script.ScriptRegistry;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Builds a Creature from template + spawn row (equipment, EventAI, mana). */
final class CreatureSpawner {
    private final Map<Integer, CreatureTemplate> creatures;
    private final AtomicInteger nextCreatureLow;
    private final Map<Integer, Integer> equipmentByEntry;
    private final Map<Integer, int[]> equipmentItems;
    private final Map<Integer, ItemTemplate> items;
    private final Supplier<Factions> factions;
    private final EventAiStore eventAiStore;
    private final SpellEngine eventAiSpells;
    private final Map<Integer, Integer> creatureMana;
    private final CreatureModels models;

    CreatureSpawner(Map<Integer, CreatureTemplate> creatures,
                    AtomicInteger nextCreatureLow,
                    Map<Integer, Integer> equipmentByEntry,
                    Map<Integer, int[]> equipmentItems,
                    Map<Integer, ItemTemplate> items,
                    Supplier<Factions> factions,
                    EventAiStore eventAiStore,
                    SpellEngine eventAiSpells,
                    Map<Integer, Integer> creatureMana,
                    CreatureModels models) {
        this.creatures = creatures;
        this.nextCreatureLow = nextCreatureLow;
        this.equipmentByEntry = equipmentByEntry;
        this.equipmentItems = equipmentItems;
        this.items = items;
        this.factions = factions;
        this.eventAiStore = eventAiStore;
        this.eventAiSpells = eventAiSpells;
        this.creatureMana = creatureMana;
        this.models = models;
    }

    Creature spawn(int entry, int map, float x, float y, float z, float o, ScriptRegistry scripts) {
        return spawn(entry, 0, map, x, y, z, o, scripts);
    }

    Creature spawn(Spawn s, ScriptRegistry scripts, org.tbc.world.ai.WaypointStore waypoints) {
        Creature c = spawn(s.entry(), s.guid(), s.map(), s.x(), s.y(), s.z(), s.o(), scripts);
        if (s.guid() > 0) {
            c.guid = Guid.HIGH_CREATURE | (s.guid() & 0xFFFFFFFFL);
            c.setGuid(org.tbc.world.net.wow8606.UpdateFields.OBJECT_FIELD_GUID, c.guid);
        }
        c.spawnDist = s.spawnDist();
        c.movementType = s.movementType();
        c.waypointPath = waypoints.pathFor(s.guid(), s.entry());
        c.respawnDelayMs = s.randomRespawnSecs() * 1000;
        c.corpseDelayMs = Math.min(c.respawnDelayMs * 9 / 10,
                org.tbc.world.combat.Combat.corpseDelayForRank(c.rank));
        c.startOocMotion();
        return c;
    }

    private Creature spawn(int entry, int spawnId, int map, float x, float y, float z, float o,
            ScriptRegistry scripts) {
        CreatureTemplate t = creatures.get(entry);
        if (t == null) {
            t = new CreatureTemplate(entry, "Creature", 10045, 7, 100, 1, 0, "", "", 0);
        }
        Creature c = new Creature();
        c.guid = Guid.HIGH_CREATURE | (nextCreatureLow.getAndIncrement() & 0xFFFFFFL);
        c.mapId = map;
        c.spawnId = Math.max(0, spawnId);
        c.relocate(x, y, z, o);
        c.spawnX = x;
        c.spawnY = y;
        c.spawnZ = z;
        c.spawnO = o;
        c.spawnEntry = entry;
        dress(c, t, scripts);
        models.addons.pose(c);
        fireEventAiSpawned(c);
        return c;
    }

    /**
     * Creature::UpdateEntry: the creature stays where it is, with the same share of its health, and becomes another
     * creature_template: look, level, faction, flags, gossip and EventAI.
     */
    void changeEntry(Creature c, int entry, ScriptRegistry scripts) {
        CreatureTemplate t = creatures.get(entry);
        if (t == null || c.entry == entry) {
            return;
        }
        double share = c.maxHealth() <= 0 ? 1 : (double) c.health() / c.maxHealth();
        c.gossipMenu = 0;
        c.eventAi = null;
        dress(c, t, scripts);
        c.setHealth(c.alive() && share > 0 ? Math.max(1, (int) Math.round(c.maxHealth() * share)) : 0);
    }

    /** Everything a creature takes from its creature_template row. */
    private void dress(Creature c, CreatureTemplate t, ScriptRegistry scripts) {
        int entry = t.entry();
        c.scriptName = t.scriptName();
        c.aiName = t.aiName() == null ? "" : t.aiName();
        c.extraFlags = t.extraFlags();
        c.inhabitType = t.inhabitType() > 0 ? t.inhabitType() : org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT;
        int display = CreatureDisplayPicker.choose(CreatureDisplayPicker.displays(t), models.displayChances.get(entry),
                models.otherGender, CreatureDisplayPicker.RANDOM);
        c.applyTemplate(entry, t.name(), display != 0 ? display : t.display(), t.faction(), t.hp(), t.level());
        c.creatureType = t.type();
        c.takeClass(models.unitClasses.getOrDefault(entry, 0));
        applyEquipment(c, entry);
        applyHeroWarriorTrainerVirtualItems(c, entry);
        c.applyCombatStats(t.minMeleeDmg(), t.maxMeleeDmg(), t.meleeAttackTime(), combatReach(t));
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES, models.armorOf(entry));
        models.elements.apply(c, entry);
        applyCreatureMana(c, t);
        c.npcFlags = t.npcFlags();
        c.rank = t.rank();
        c.corpseDelayMs = Math.min(c.respawnDelayMs * 9 / 10,
                org.tbc.world.combat.Combat.corpseDelayForRank(c.rank));
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_NPC_FLAGS, t.npcFlags());
        CreatureTemplateFields.apply(c, t, models.unitFlags.getOrDefault(entry, 0),
                models.dynamicFlags.getOrDefault(entry, 0));
        CreatureStaticFlags.apply(c, models.staticFlags.getOrDefault(entry, 0));
        Factions fac = factions.get();
        if (fac != null) {
            org.tbc.world.combat.FactionTemplate ft = fac.template(c);
            c.neutralToAll = ft != null && ft.isNeutralToAll();
        }
        org.tbc.world.ai.FactorySelector.selectAI(c, scripts);
        List<EventAi.Script> rows = eventAiStore.scriptsFor(entry, c.spawnId);
        if (!rows.isEmpty()) {
            if (c.eventAi == null) {
                c.eventAi = new EventAi();
            }
            c.eventAi.load(rows);
        } else if (entry == 103) {
            if (c.eventAi == null) {
                c.eventAi = new EventAi();
            }
            c.eventAi.load(List.of(EventAi.Script.aggroCast(7164)));
        } else if (entry == 17849) {
            // ACID Slain Outrunner — Permanent Feign Death on spawn (in-memory / missing SQL row).
            if (c.eventAi == null) {
                c.eventAi = new EventAi();
            }
            c.eventAi.load(List.of(EventAi.Script.spawnedCast(
                    SpellEngine.PERMANENT_FEIGN_DEATH,
                    EventAi.CAST_FORCE_TARGET_SELF
                            | EventAi.CAST_AURA_NOT_PRESENT)));
        }
    }

    /**
     * CMaNGOS Creature::LoadEquipment from the template's EquipmentTemplateId.
     * A missing item id leaves the slot empty. The hero-trainer override still runs after this.
     */
    void applyEquipment(Creature c, int entry) {
        wear(c, equipmentByEntry.getOrDefault(entry, 0));
    }

    /** The items of a creature_equip_template row in its hands; with 0 those of its own template. */
    void equip(Creature c, int set) {
        wear(c, set > 0 ? set : equipmentByEntry.getOrDefault(c.entry, 0));
    }

    private void wear(Creature c, int set) {
        int[] slots = equipmentItems.get(set);
        if (slots == null) {
            return;
        }
        for (int i = 0; i < 3 && i < slots.length; i++) {
            int itemId = slots[i];
            if (itemId <= 0) {
                c.clearVirtualItem(i);
                continue;
            }
            ItemTemplate item = items.get(itemId);
            if (item == null || item.displayId <= 0 || item.displayId == itemId) {
                continue;
            }
            c.setVirtualItem(i, item.displayId, item.itemClass, item.subClass, item.unk, item.material,
                    item.inventoryType, item.sheath);
        }
    }

    private static void applyHeroWarriorTrainerVirtualItems(Creature c, int entry) {
        if (entry != org.tbc.world.classless.HeroClassUnlock.NPC_HERO_WARRIOR_TRAINER) {
            return;
        }
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY,
                org.tbc.world.classless.HeroClassUnlock.VIRTUAL_ITEM_SWORD_DISPLAY);
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1,
                org.tbc.world.classless.HeroClassUnlock.VIRTUAL_ITEM_SHIELD_DISPLAY);
    }

    /** CreatureEventAI EVENT_T_SPAWNED — must run before the first CREATE so corpse flags are on the wire. */
    void fireEventAiSpawned(Creature c) {
        if (c == null || c.eventAi == null) {
            return;
        }
        List<java.util.function.Consumer<EventAi.SpellCast>> later = new ArrayList<>();
        c.eventAi.onSpawned(c, new EventAi.SpellCast() {
            @Override
            public void cast(Creature cr, Unit t, int spellId) {
                SpellEngine.SpellInfo info = eventAiSpells.info(spellId);
                if (info != null) {
                    eventAiSpells.apply(cr, t == null ? cr : t, info, 0L);
                } else if (t == null || t == cr) {
                    cr.spawnCasts.add(spellId);
                    cr.addonAurasDue = true;
                }
            }

            @Override
            public void say(Creature cr, Unit t, int textId) {
                later.add(sink -> sink.say(cr, t, textId));
            }

            @Override
            public void sayTemplate(Creature cr, Unit t, int templateId) {
                later.add(sink -> sink.sayTemplate(cr, t, templateId));
            }

            @Override
            public boolean act(Creature cr, Unit t, EventAi.Action a) {
                later.add(sink -> sink.act(cr, t, a));
                return true;
            }

            @Override
            public void relay(Creature cr, Unit source, int relayId) {
                later.add(sink -> sink.relay(cr, source, relayId));
            }

            @Override
            public void despawn(Creature cr, int delayMs) {
                later.add(sink -> sink.despawn(cr, delayMs));
            }

            @Override
            public void throwAiEvent(Creature cr, int type, int radius, Unit invoker) {
                later.add(sink -> sink.throwAiEvent(cr, type, radius, invoker));
            }
        });
        c.afterSpawn = List.copyOf(later);
    }

    /**
     * CMaNGOS SelectLevel mana: MinLevelMana × PowerMultiplier, UnitClass mage → POWER_MANA.
     */
    void applyCreatureMana(Creature c, CreatureTemplate t) {
        if (c == null) {
            return;
        }
        int mana = creatureMana.getOrDefault(c.entry, 0);
        if (mana <= 0) {
            return;
        }
        float mult = t == null ? 1f : t.powerMultiplier();
        if (mult > 0f && mult != 1f) {
            mana = Math.max(1, Math.round(mana * mult));
        }
        c.applyMana(mana);
    }

    private float combatReach(CreatureTemplate t) {
        if (t.combatReach() > 0f) {
            return t.combatReach();
        }
        Float fromModel = models.combatReach.get(t.display());
        if (fromModel != null && fromModel > 0f) {
            return fromModel;
        }
        return 1.5f;
    }
}
