package org.tbc.world.spell;

import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Skills;
import org.tbc.world.loot.LootBag;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.IntBinaryOperator;

/**
 * Fishing: the spell throws a bobber on the water and channels. After a while a fish bites, and a click within five
 * seconds takes it out of the zone or out of a school next to the bobber.
 *
 * <p>Changes when: fishing has to go in another way.
 * <p>Works with: {@link SpellRules} (starts the cast), {@code FishingWaters} (where water is), {@link LootBag} (the
 * catch), {@link WeaponSkills} (the pole), {@link SummonedObjects} (takes the bobber away).
 */
public final class Fishing {
    static final int SPELL_FAILED_LINE_OF_SIGHT = 0x2C;
    static final int SPELL_FAILED_NOT_FISHABLE = 0x36;
    /** The bobber leaves a fish this long (FISHING_BOBBER_READY_TIME). */
    private static final int BITE_MS = 5_000;
    /** Spell::EffectTransmitted: how long before the end of the channel the fish bites. */
    private static final int[] BITES_BEFORE_END_MS = {3_000, 7_000, 13_000, 17_000};
    /** SpellRange.dbc 8. */
    private static final float NEAREST = 10f;
    private static final float FARTHEST = 20f;
    /** GameObject::LookupFishingHoleAround: 20 yards and the contact distance. */
    private static final float SCHOOL_REACH = 20.5f;
    private static final int STEPS = 1_000;

    /** The world around the bobber. */
    public interface Waters {
        /** {@link Float#NaN} on dry land. */
        float surface(int mapId, float x, float y);

        boolean clear(Player from, float x, float y, float z);

        /** The most precise area first, then its zone. */
        int[] areas(Player p, float x, float y);
    }

    private static final class Line {
        private final GameObject bobber;
        private final GameMap map;
        private final long bitesAtMs;
        private boolean biting;

        private Line(GameObject bobber, GameMap map, long bitesAtMs) {
            this.bobber = bobber;
            this.map = map;
            this.bitesAtMs = bitesAtMs;
        }
    }

    private record Spot(float x, float y, float z) {
    }

    /** Set by the world. */
    public Waters waters;
    private final Map<Player, Spot> aimed = new HashMap<>();
    private final Map<Player, Line> lines = new HashMap<>();
    /** Bobbers with a catch on them whose loot window is open. */
    private final Map<Player, Line> caught = new HashMap<>();
    private IntBinaryOperator between = (low, high) -> ThreadLocalRandom.current().nextInt(low, high + 1);

    /** Both ends count. */
    public void roll(IntBinaryOperator between) {
        this.between = between;
    }

    private static boolean throwsBobber(SpellEngine e, SpellInfo sp) {
        GameObjectTemplate t = e.objectMgr() == null ? null : e.objectMgr().gameObject(sp.misc());
        return t != null && t.type == GameObjectUse.TYPE_FISHING_BOBBER;
    }

    /** Picks the place of the bobber, 10 to 20 yards ahead: 0, or the reason that the client shows. */
    int castError(SpellEngine e, Player p, SpellInfo sp) {
        if (!throwsBobber(e, sp)) {
            return 0;
        }
        Item pole = p.durability.usable(Player.EQUIPMENT_SLOT_MAINHAND);
        if (pole == null || pole.itemClass != Player.ITEM_CLASS_WEAPON
                || pole.subClass != WeaponSkills.ITEM_SUBCLASS_WEAPON_FISHING_POLE) {
            return WeaponEnchants.SPELL_FAILED_EQUIPPED_ITEM_CLASS;
        }
        float reach = p.getFloat(UpdateFields.UNIT_FIELD_BOUNDINGRADIUS);
        float yards = NEAREST + part() * (FARTHEST - NEAREST) + reach;
        float angle = p.o + (FARTHEST - NEAREST) / (FARTHEST + reach) * (part() - 0.5f);
        float x = p.x + yards * (float) Math.cos(angle);
        float y = p.y + yards * (float) Math.sin(angle);
        float surface = waters.surface(p.mapId, x, y);
        if (Float.isNaN(surface)) {
            return SPELL_FAILED_NOT_FISHABLE;
        }
        if (!waters.clear(p, x, y, surface)) {
            return SPELL_FAILED_LINE_OF_SIGHT;
        }
        aimed.put(p, new Spot(x, y, surface));
        return 0;
    }

    private float part() {
        return between.applyAsInt(0, STEPS) / (float) STEPS;
    }

    /** False when the spell puts something else in the world. */
    boolean cast(SpellEngine e, Player p, SpellInfo sp, long nowMs) {
        Spot spot = throwsBobber(e, sp) ? aimed.remove(p) : null;
        if (spot == null) {
            return false;
        }
        forget(p);
        GameObject bobber = SpellTransmitted.place(e, p, sp.misc(), spot.x, spot.y, spot.z);
        int before = BITES_BEFORE_END_MS[between.applyAsInt(0, BITES_BEFORE_END_MS.length - 1)];
        lines.put(p, new Line(bobber, e.effectMap, nowMs + e.combo.durationMs(e, sp, p) - before));
        return true;
    }

    /** The channel holds on to the bobber; 0 for every other channel. */
    long bobberOf(Player p) {
        Line line = lines.get(p);
        return line == null ? 0L : line.bobber.guid;
    }

    /** The channel ended without a catch. */
    void ended(Player p) {
        Line line = lines.remove(p);
        if (line != null) {
            SummonedObjects.vanish(line.map, line.bobber);
        }
    }

    void update(SpellEngine e, long nowMs) {
        for (Player p : List.copyOf(caught.keySet())) {
            if (caught.get(p).map.players.get(p.guid) != p) {
                forget(p);
            }
        }
        for (Player p : List.copyOf(lines.keySet())) {
            Line line = lines.get(p);
            if (!line.biting && nowMs >= line.bitesAtMs) {
                line.biting = true;
                splash(line);
            } else if (nowMs >= line.bitesAtMs + BITE_MS) {
                p.session.send(Opcodes.SMSG_FISH_NOT_HOOKED, new byte[0]);
                e.cancelChannel(p, p.session::send);
            }
        }
    }

    private static void splash(Line line) {
        line.bobber.state = GameObjectUse.STATE_ACTIVE;
        var state = UpdateBuilder.maybeCompress(
                UpdateBuilder.valuesGameObject(line.bobber, UpdateFields.GAMEOBJECT_STATE));
        for (Player near : line.map.players.values()) {
            if (near.session != null && near.distance2d(line.bobber) <= GameMap.VISIBILITY) {
                near.session.send(state.opcode(), state.payload());
                GameObjectUse.sendCustomAnim(near.session::send, line.bobber.guid, 0);
            }
        }
    }

    /** CMSG_GAMEOBJ_USE. False when {@code guid} is not a bobber; that of somebody else does nothing. */
    public boolean clicked(World world, Player p, GameMap map, long guid, BiConsumer<Integer, byte[]> send) {
        GameObject bobber = map.gameObjects.get(guid);
        if (bobber == null || bobber.type != GameObjectUse.TYPE_FISHING_BOBBER) {
            return false;
        }
        Line line = lines.get(p);
        if (line == null || line.bobber != bobber) {
            return true;
        }
        if (!line.biting) {
            send.accept(Opcodes.SMSG_FISH_NOT_HOOKED, new byte[0]);
        } else {
            reelIn(world, p, line, send);
        }
        world.spells.cancelChannel(p, send);
        return true;
    }

    /** GameObject::Use. A school gives its fish whatever the skill (SkillFail.Possible.FishingPool). */
    private void reelIn(World world, Player p, Line line, BiConsumer<Integer, byte[]> send) {
        int[] areas = waters.areas(p, line.bobber.x, line.bobber.y);
        int spare = p.skills.skillTotal(Content.SKILL_FISHING) - required(world.objectMgr.loot.fishingSkill, areas);
        boolean hooked = spare >= 0 && spare + 5 >= between.applyAsInt(1, 100);
        GameObject school = school(line);
        practise(p);
        if (school != null) {
            p.lootGuid = school.guid;
            p.caught = LootBag.fish(world, p, world.objectMgr.gameObjectLoot.get(school.lootId));
        } else if (hooked) {
            // The bobber stays until the window closes.
            lines.remove(p);
            caught.put(p, line);
            p.lootGuid = line.bobber.guid;
            p.caught = LootBag.fish(world, p, fish(world.objectMgr.loot.fish, areas));
        } else {
            send.accept(Opcodes.SMSG_FISH_ESCAPED, new byte[0]);
            return;
        }
        send.accept(Opcodes.SMSG_LOOT_RESPONSE, p.caught.show(p, p.lootGuid));
    }

    private static int required(Map<Integer, Integer> skills, int[] areas) {
        for (int area : areas) {
            if (skills.containsKey(area)) {
                return skills.get(area);
            }
        }
        return 0;
    }

    private static List<LootRow> fish(Map<Integer, List<LootRow>> tables, int[] areas) {
        for (int area : areas) {
            if (tables.containsKey(area)) {
                return tables.get(area);
            }
        }
        return List.of();
    }

    private static GameObject school(Line line) {
        GameObject nearest = null;
        double reach = SCHOOL_REACH;
        for (GameObject go : line.map.gameObjects.values()) {
            if (go.type == GameObjectUse.TYPE_FISHING_HOLE && go.spawned && line.bobber.distance2d(go) <= reach) {
                nearest = go;
                reach = line.bobber.distance2d(go);
            }
        }
        return nearest;
    }

    private void practise(Player p) {
        int steps = Skills.fishingStepsNeededToLevelUp(p.skills.skillValue(Content.SKILL_FISHING));
        p.skills.updateFishingSkill(() -> between.applyAsInt(0, steps));
    }

    /** Loot::Release: the bobber goes; a school goes after a few catches and comes back later. */
    public void released(World world, Player p, GameMap map, long guid) {
        p.caught = null;
        forget(p);
        GameObject school = map.gameObjects.get(guid);
        if (school == null || !school.spawned) {
            return;
        }
        school.opens++;
        if (school.opens < between.applyAsInt(school.minOpens, school.maxOpens)) {
            return;
        }
        byte[] gone = Gathering.empty(world, school);
        for (Player near : map.players.values()) {
            if (near.session != null) {
                near.session.destroyObject(guid, gone);
            }
        }
    }

    private void forget(Player p) {
        Line line = caught.remove(p);
        if (line != null) {
            SummonedObjects.vanish(line.map, line.bobber);
        }
    }
}
