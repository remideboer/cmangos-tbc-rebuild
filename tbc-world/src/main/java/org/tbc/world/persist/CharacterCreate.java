package org.tbc.world.persist;

import org.tbc.world.content.ChrStatic;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.util.List;

/** Makes a new character of a race and class, with its start place, spells, bars and gear (CMaNGOS Player::Create). */
final class CharacterCreate {
    private CharacterCreate() {}

    static Player create(CharacterStore store, int accountId, String name, int race, int clazz, int gender,
                         int skin, int face, int hair, int hairColor, int facial, ObjectMgr mgr) {
        if (!ChrStatic.playable(race, clazz)) {
            return null;
        }
        if (store.nameInUse(name)) {
            return null;
        }
        boolean classless = org.tbc.world.classless.ClasslessCharacterPolicy.isClasslessClass(clazz);
        Player p = new Player();
        p.guid = Guid.player(store.allocateGuid());
        p.accountId = accountId;
        p.name = name;
        p.race = race;
        p.clazz = clazz;
        p.gender = gender;
        p.skin = skin;
        p.face = face;
        p.hairStyle = hair;
        p.hairColor = hairColor;
        p.facialHair = facial;
        p.level = 1;
        p.atLogin = Player.AT_LOGIN_FIRST;
        p.cinematic = 0;
        CharacterStore.fillRace(p);
        p.reputations.seedCreateDefaults(p.team);
        org.tbc.world.content.FlightPaths.giveStartingNodes(p);
        if (org.tbc.world.CrossFaction.enabled()) {
            p.reputations.applyCrossFactionNeutral(p.team);
        }
        if (classless) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyCreate(p, mgr, store::nextItemGuid);
            if (mgr != null) {
                mgr.applyCreateSkills(p);
            }
        } else {
            var ci = mgr.create(race, clazz);
            p.mapId = ci.map();
            p.zoneId = ci.zone();
            p.relocate(ci.x(), ci.y(), ci.z(), ci.o());
            p.bindMap = ci.map();
            p.bindZone = ci.zone();
            p.bindX = ci.x();
            p.bindY = ci.y();
            p.bindZ = ci.z();
            List<Integer> sp = mgr.createSpells.get((int) ObjectMgr.key(race, clazz));
            if (sp != null) {
                org.tbc.world.content.CreateSecondaries.spellsOfClass(p, sp);
            }
            CharacterStore.applyCreateActions(p, mgr);
            if (mgr != null) {
                mgr.giveStartItems(p, store::nextItemGuid);
                mgr.applyCreateSkills(p);
            }
            CharacterStore.initStatsForLevel(p, mgr);
        }
        p.applyCreateFields();
        if (mgr != null) {
            mgr.grantCreateSecondaries(p);
        }
        org.tbc.world.HunterBeastControl.grantIfHunter(p);
        if (classless) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyPowers(p);
        }
        store.persistNew(p);
        store.addToAccount(accountId, p);
        return p;
    }
}
