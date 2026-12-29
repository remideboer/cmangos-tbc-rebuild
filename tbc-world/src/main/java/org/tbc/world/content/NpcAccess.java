package org.tbc.world.content;

import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.combat.Helpless;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.IntPredicate;
import java.util.function.ToIntBiFunction;

/** Player::GetNPCIfCanInteractWith: the one question that every window of an NPC asks first. */
public final class NpcAccess {
    /** Any npc flag will do. */
    public static final int ANY = 0;
    private static final int SPIRIT_SERVICE = Content.UNIT_NPC_FLAG_SPIRITHEALER | Content.UNIT_NPC_FLAG_SPIRITGUIDE;
    /** CreatureDefines.h CreatureTypeFlags::VISIBLE_TO_GHOSTS. */
    private static final int TYPE_FLAG_VISIBLE_TO_GHOSTS = 0x00000002;

    private final ObjectMgr mgr;
    private ToIntBiFunction<Unit, Unit> reaction = (a, b) -> FactionTemplate.REP_NEUTRAL;
    private IntPredicate talksInForm = form -> true;

    NpcAccess(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    /** @param talksInForm whether a player in this shape may talk to an NPC */
    public void judgeBy(ToIntBiFunction<Unit, Unit> reaction, IntPredicate talksInForm) {
        this.reaction = reaction;
        this.talksInForm = talksInForm;
    }

    /**
     * @param flag the npc flag it must have, or {@link #ANY}
     * @return null when the player cannot use it now
     */
    public Creature find(Player p, GameMap map, long guid, int flag) {
        Creature npc = Content.creature(map, guid);
        boolean may = npc != null && (flag == ANY || (npc.npcFlags & flag) != 0) && refusal(p, npc) == null
                && inReach(p, npc, 0f);
        return may ? npc : null;
    }

    /**
     * Player::GetNPCIfCanInteractWith → IsWithinDistInMap(INTERACTION_DISTANCE): 3D distance
     * against INTERACTION_DISTANCE plus both combat reaches.
     */
    public static boolean inReach(Player p, Creature c, float slack) {
        float maxDist = Content.INTERACT_RANGE + slack + p.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                + c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        double dx = p.x - c.x;
        double dy = p.y - c.y;
        double dz = p.z - c.z;
        return dx * dx + dy * dy + dz * dz < (double) maxDist * maxDist;
    }

    /** Unit::CanInteractNow and CanInteract, without the distance. @return why not, null when it may */
    public String refusal(Player p, Creature npc) {
        String mine = ofPlayer(p);
        return mine != null ? mine : ofNpc(p, npc);
    }

    private String ofPlayer(Player p) {
        if (has(p, Unit.UNIT_FLAG_TAXI_FLIGHT)) {
            return "you are on a flight path";
        }
        if (!p.alive() && !p.ghost) {
            return "you are dead";
        }
        if (Helpless.is(p) || charmed(p) || p.isFeigningDeath()) {
            return "you have no control of yourself";
        }
        return talksInForm.test(p.shapeshiftForm()) ? null : "not in this shape";
    }

    private String ofNpc(Player p, Creature npc) {
        if (!npc.alive()) {
            return "it is dead";
        }
        if (charmed(npc)) {
            return npc.name + " obeys somebody else";
        }
        if (npc.victim != 0) {
            return npc.name + " is fighting";
        }
        if (has(npc, Unit.UNIT_FLAG_UNINTERACTIBLE)) {
            return npc.name + " cannot be clicked";
        }
        if (npc.npcFlags == 0) {
            return npc.name + " has nothing to say";
        }
        boolean spirit = (npc.npcFlags & SPIRIT_SERVICE) != 0;
        if (p.ghost ? !spirit && !seenByGhosts(npc) : spirit) {
            return npc.name + (p.ghost ? " does not see a ghost" : " only sees ghosts");
        }
        return reaction.applyAsInt(p, npc) < FactionTemplate.REP_NEUTRAL || reaction.applyAsInt(npc, p) < FactionTemplate.REP_NEUTRAL
                ? npc.name + " is not friendly" : null;
    }

    private boolean seenByGhosts(Creature npc) {
        CreatureTemplate t = mgr.creature(npc.entry);
        return t != null && (t.typeFlags() & TYPE_FLAG_VISIBLE_TO_GHOSTS) != 0;
    }

    private static boolean charmed(Unit u) {
        return u.getGuid(UpdateFields.UNIT_FIELD_CHARMEDBY) != 0;
    }

    private static boolean has(Unit u, int flag) {
        return (u.getInt(UpdateFields.UNIT_FIELD_FLAGS) & flag) != 0;
    }
}
