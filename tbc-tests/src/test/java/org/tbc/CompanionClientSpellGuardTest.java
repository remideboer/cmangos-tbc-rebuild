package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.CombatPacketAudit;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Companion actions (melee, heal, buff) put only spell ids on the wire that the represented
 * character really has. Any other id (server-side / invented helper) would be unknown to the
 * 8606 Spell.dbc and stall the client combat log (context pack combatlog-companion-block).
 */
class CompanionClientSpellGuardTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @AfterEach
    void reset() {
        CombatPacketAudit.setClientSpells(Set.of());
    }

    @Test
    void companionMeleeHealAndBuffSendOnlyTheAltsOwnSpellIds() {
        World world = World.inMemory();
        WowClientDouble ownerClient = new WowClientDouble();
        ownerClient.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        ownerClient.login(world, created.guid);
        Player owner = ownerClient.session().player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.spells.add(SpellEngine.POWER_WORD_FORTITUDE);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.actionButtons[1] = SpellEngine.POWER_WORD_FORTITUDE;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        assertNotNull(body);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(40);
        Set<Integer> known = new HashSet<>(owner.companion.snapshot().spells);
        CombatPacketAudit.setClientSpells(known);

        // Heal (cast time) → buff → melee on a prey.
        CompanionBehavior.tick(world, owner, 50);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }
        owner.setHealth(200);
        CompanionBehavior.tick(world, owner, 1500);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, 50);
        }
        Creature prey = world.objectMgr.spawnCreature(6, owner.mapId, owner.x, owner.y, owner.z, owner.o,
                world.scripts);
        world.map(owner.mapId, owner.instanceId).add(prey);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500);
        prey.setHealth(500);
        owner.victim = prey.guid;
        for (int i = 0; i < 10; i++) {
            CompanionBehavior.tick(world, owner, 500);
        }

        assertEquals(0, CombatPacketAudit.unknownSent(),
                "companion packets carry a spell id the alt does not have (see world.log WARN)");
        assertEquals(0, CombatPacketAudit.petWithoutNumber(),
                "companion combat packets name a pet GUID without pet number");
    }

    @Test
    void companionGuidCarriesPetNumberLikeCmangosPet() {
        World world = World.inMemory();
        WowClientDouble ownerClient = new WowClientDouble();
        ownerClient.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        ownerClient.login(world, created.guid);
        Player owner = ownerClient.session().player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);

        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();

        assertNotNull(body);
        int petNumber = body.getInt(UpdateFields.UNIT_FIELD_PETNUMBER);
        assertEquals(Guid.HIGH_PET, body.guid & 0xFFFF000000000000L);
        assertEquals(petNumber, Guid.petNumber(body.guid), "Pet::Create: GUID entry slot = pet number");
        assertEquals(owner.pet.guid, body.guid);
        assertEquals(true, petNumber != 0);
    }
}
