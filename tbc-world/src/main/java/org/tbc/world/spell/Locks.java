package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntBinaryOperator;

/**
 * Lock.dbc: which key, or how much of which skill, opens an ore vein, a chest, a door or a lockbox.
 *
 * <p>Changes when: the client file describes locks in another way, or something else can open one.
 * <p>Works with: {@link Gathering}, {@link Harvest} and {@link SpellEngine} (ask it), {@link GameObjectUse} (which
 * objects have a lock), {@link DbcFile} (reads the file).
 */
public final class Locks {
    private static final Logger log = LoggerFactory.getLogger(Locks.class);

    static final int SPELL_FAILED_ALREADY_OPEN = 0x07;
    static final int SPELL_FAILED_CHEST_IN_USE = 0x17;
    static final int SPELL_FAILED_ITEM_GONE = 0x28;
    public static final int SPELL_FAILED_LOW_CASTLEVEL = 0x2E;
    public static final int SPELL_FAILED_TRY_AGAIN = 0x7F;
    /** LockKeyType. */
    public static final int KEY_ITEM = 1;
    public static final int KEY_SKILL = 2;
    private static final int WAYS = 8;
    static final int MAX_SKILL = 375;

    /** One way in: a key item by its entry, or a lock type that a spell must have, with the skill it takes. */
    public record Way(int type, int index, int skill) {
        /** Anyone can open it by hand. */
        boolean byHand() {
            return type == KEY_SKILL && skill == 0 && skillForLockType(index) == 0;
        }
    }

    private final Map<Integer, List<Way>> locks = new HashMap<>();
    private IntBinaryOperator between = (low, high) -> ThreadLocalRandom.current().nextInt(low, high + 1);

    /** Without the file every lock opens, as if it asked for nothing. */
    public void load(Path dataDir) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve("Lock.dbc");
        if (file == null || !Files.isRegularFile(file)) {
            log.warn("Lock.dbc not found: ores, chests and doors open without the right skill or key");
            return;
        }
        try {
            for (int[] row : DbcFile.load(file).records) {
                List<Way> ways = new ArrayList<>();
                for (int i = 0; i < WAYS; i++) {
                    if (row[1 + i] != 0) {
                        ways.add(new Way(row[1 + i], row[1 + WAYS + i], row[1 + 2 * WAYS + i]));
                    }
                }
                locks.put(row[0], ways);
            }
            log.info("loaded {} locks", locks.size());
        } catch (Exception e) {
            log.warn("Lock.dbc not loaded: {}", e.getMessage());
        }
    }

    public void put(int id, Way... ways) {
        locks.put(id, List.of(ways));
    }

    /** The roll of an attempt that is hard for its skill; both ends count. */
    public void roll(IntBinaryOperator between) {
        this.between = between;
    }

    /** An attempt that is just within reach fails now and then. */
    boolean resists(int value, int required) {
        return required > between.applyAsInt(value - 25, value + 37);
    }

    static boolean opens(SpellEngine.SpellInfo sp) {
        return sp != null && (sp.effect() == SpellEngine.EFFECT_OPEN_LOCK
                || sp.effect() == SpellEngine.EFFECT_OPEN_LOCK_ITEM);
    }

    /** GameObjectInfo::GetLockId. */
    static int lockId(ObjectMgr mgr, GameObject go) {
        GameObjectTemplate t = mgr == null ? null : mgr.gameObject(go.entry);
        if (t == null || t.data == null || t.data.length < 2) {
            return 0;
        }
        return switch (go.type) {
            case GameObjectUse.TYPE_DOOR, GameObjectUse.TYPE_BUTTON -> t.data[1];
            case GameObjectUse.TYPE_QUESTGIVER, GameObjectUse.TYPE_CHEST, GameObjectUse.TYPE_TRAP,
                    GameObjectUse.TYPE_GOOBER -> t.data[0];
            default -> 0;
        };
    }

    public static int lockId(ObjectMgr mgr, Item item) {
        ItemTemplate t = mgr == null ? null : mgr.item(item.entry);
        return t == null ? 0 : t.lockId;
    }

    /** Whether a hand is enough. A locked one asks for a key or a skill even when its lock also names a way by hand. */
    public boolean byHand(ObjectMgr mgr, GameObject go) {
        List<Way> ways = locks.get(lockId(mgr, go));
        if (ways == null) {
            return true;
        }
        return (go.flags & GameObjectUse.GO_FLAG_LOCKED) == 0 && (ways.isEmpty() || ways.stream().anyMatch(Way::byHand));
    }

    /** The skill that this lock takes from a spell with {@code lockType}; 1 when it does not say. */
    public int required(int lockId, int lockType) {
        for (Way way : locks.getOrDefault(lockId, List.of())) {
            if (way.type() == KEY_SKILL && way.index() == lockType) {
                return Math.max(1, way.skill());
            }
        }
        return 1;
    }

    /**
     * Spell::CheckCast for an "Opening" spell, a gathering spell, Pick Lock or a key.
     *
     * @param finishing the cast bar is full: only then a hard lock may resist
     * @return 0, or the reason the client shows
     */
    int castError(SpellEngine e, Player p, GameMap map, SpellEngine.SpellInfo sp, SpellCastTargets targets,
                  boolean finishing) {
        if (!opens(sp) || locks.isEmpty()) {
            return 0;
        }
        ObjectMgr mgr = e.wiring().objectMgr();
        int lock;
        boolean byHand = true;
        if (targets.gameObjectGuid != 0) {
            GameObject go = map.gameObjects.get(targets.gameObjectGuid);
            if (go == null || !go.spawned) {
                return SpellEngine.SPELL_FAILED_BAD_TARGETS;
            }
            if (p.distance2d(go) > Content.INTERACT_RANGE) {
                return SpellEngine.SPELL_FAILED_OUT_OF_RANGE;
            }
            if (finishing && (go.flags & GameObjectUse.GO_FLAG_IN_USE) != 0) {
                return SPELL_FAILED_CHEST_IN_USE;
            }
            lock = lockId(mgr, go);
            byHand = (go.flags & GameObjectUse.GO_FLAG_LOCKED) == 0;
        } else {
            Item item = WeaponEnchants.carried(p, targets.itemGuid);
            if (item == null) {
                return targets.itemGuid == 0 ? SpellEngine.SPELL_FAILED_BAD_TARGETS : SPELL_FAILED_ITEM_GONE;
            }
            lock = (item.flags & Content.ITEM_DYNFLAG_UNLOCKED) != 0 ? 0 : lockId(mgr, item);
        }
        if (lock == 0) {
            return SPELL_FAILED_ALREADY_OPEN;
        }
        return fits(p, sp, lock, byHand, targets.castItemGuid, finishing);
    }

    /** Spell::CanOpenLock, and the chance that an attempt just within reach fails. */
    private int fits(Player p, SpellEngine.SpellInfo sp, int lock, boolean byHand, long castItem, boolean finishing) {
        List<Way> ways = locks.get(lock);
        if (ways == null) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        Item key = WeaponEnchants.carried(p, castItem);
        for (Way way : ways) {
            if (way.type() == KEY_ITEM && key != null && key.entry == way.index()) {
                return 0;
            }
            if (way.type() != KEY_SKILL || way.index() != sp.misc() || way.byHand() && !byHand) {
                continue;
            }
            int skill = skillForLockType(way.index());
            if (skill == 0) {
                return 0;
            }
            // The value of a skeleton key is on the key; that of a player's spell is the skill of the player.
            int value = castItem != 0 ? sp.minDmg() : p.skillTotal(skill);
            if (value < way.skill()) {
                return SPELL_FAILED_LOW_CASTLEVEL;
            }
            boolean sure = value >= MAX_SKILL && (skill == Content.SKILL_HERBALISM || skill == Content.SKILL_MINING);
            return finishing && !sure && resists(value, way.skill())
                    ? SPELL_FAILED_TRY_AGAIN : 0;
        }
        return ways.isEmpty() && byHand ? 0 : SpellEngine.SPELL_FAILED_BAD_TARGETS;
    }

    /** SharedDefines.h SkillByLockType. */
    public static final int LOCKTYPE_PICKLOCK = 1;
    public static final int LOCKTYPE_HERBALISM = 2;
    public static final int LOCKTYPE_MINING = 3;
    public static final int LOCKTYPE_FISHING = 19;

    public static int skillForLockType(int lockType) {
        return switch (lockType) {
            case LOCKTYPE_PICKLOCK -> Content.SKILL_LOCKPICKING;
            case LOCKTYPE_HERBALISM -> Content.SKILL_HERBALISM;
            case LOCKTYPE_MINING -> Content.SKILL_MINING;
            case LOCKTYPE_FISHING -> Content.SKILL_FISHING;
            default -> 0;
        };
    }
}
